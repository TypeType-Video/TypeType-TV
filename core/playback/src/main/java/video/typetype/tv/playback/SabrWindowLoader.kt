package video.typetype.tv.playback

import dev.typetype.player.PlaybackBufferedRange
import dev.typetype.player.PlaybackLoadCancellation
import dev.typetype.player.PlaybackWindow
import dev.typetype.player.PlaybackWindowLoader
import dev.typetype.player.PlaybackWindowRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import video.typetype.tv.data.api.SabrApi
import video.typetype.tv.data.dto.SabrBufferedRangeDto
import video.typetype.tv.data.dto.SabrSessionRequest
import video.typetype.tv.data.dto.SabrWindowDto
import video.typetype.tv.data.dto.SabrWindowRequest
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.data.net.FailureCategory
import video.typetype.tv.data.net.refusedByYoutube
import video.typetype.tv.data.net.throughYoutubeRepair

class SabrWindowLoader(
    private val api: SabrApi,
    private val session: SabrSession,
    private val mapper: SabrWindowMapper,
    private val scope: CoroutineScope,
    private val maxPolls: Int = MAX_POLLS,
    private val windowDeadlineMillis: Long = WINDOW_DEADLINE_MILLIS,
    private val tokenRenewalWaitMillis: Long = TOKEN_RENEWAL_WAIT_MILLIS,
    private val youtubeRepair: MutableStateFlow<Boolean> = MutableStateFlow(false),
) : PlaybackWindowLoader {

    @Volatile
    private var renewingToken = false

    @Volatile
    private var serverUnavailable = false

    @Volatile
    private var repairing = false

    @Volatile
    private var lastWindow: PlaybackWindow? = null

    suspend fun firstWindow(positionMs: Long): PlaybackWindow = awaitWindow { WindowPosition(positionMs, emptyList()) }

    override fun load(
        request: () -> PlaybackWindowRequest,
        callback: (Result<PlaybackWindow>) -> Unit,
    ): PlaybackLoadCancellation = run(callback) {
        // Read again on every poll: the server holds the next window until the player has moved on.
        awaitWindow {
            val current = request()
            WindowPosition(current.positionUs / MICROS_PER_MILLI, current.bufferedRanges)
        }
    }

    override fun seek(positionUs: Long, callback: (Result<PlaybackWindow>) -> Unit): PlaybackLoadCancellation =
        run(callback) { seekTo(positionUs / MICROS_PER_MILLI) }

    override fun release() {
        scope.cancel()
    }

    private fun run(
        callback: (Result<PlaybackWindow>) -> Unit,
        block: suspend () -> PlaybackWindow,
    ): PlaybackLoadCancellation {
        val job = scope.launch {
            val result = try {
                Result.success(block())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                Result.failure(failure)
            }
            callback(result)
        }
        return PlaybackLoadCancellation { job.cancel() }
    }

    private suspend fun seekTo(positionMs: Long): PlaybackWindow {
        try {
            session.adopt(afterRepair { api.seek(session.sessionId, sessionRequest(positionMs)) })
        } catch (failure: ApiException) {
            // The server drops the session YouTube refused: the seek goes on in a fresh one.
            if (!isSessionLost(failure) || !session.canRecover()) throw failure
            createFreshSession(positionMs)
        }
        return awaitWindow { WindowPosition(positionMs, emptyList()) }
    }

    // A stuck session is replaced in place once, as the Android app does, so the player keeps its buffer instead of
    // being rebuilt; only a second stall is reported.
    private suspend fun awaitWindow(position: () -> WindowPosition): PlaybackWindow {
        pollWithinDeadline(position)?.let { return it }
        if (session.canRecover()) {
            createFreshSession(position().positionMs)
            pollWithinDeadline(position)?.let { return it }
        }
        throw ApiException(ApiFailure(FailureCategory.Network, null, "sabr_timeout", "The video did not become ready", null))
    }

    // When YouTube asks a resumed session to attest, the server replaces its token session before telling the
    // player to start a fresh one; a fresh session opened sooner would get the refused token again. That wait,
    // reported as a blocker, does not count against the deadline, up to a bound of its own. A server that answers
    // only 5xx is waited for the same way: a fresh session asked from it would fail too and reload the video.
    private suspend fun pollWithinDeadline(position: () -> WindowPosition): PlaybackWindow? {
        val started = System.nanoTime()
        while (true) {
            renewingToken = false
            serverUnavailable = false
            withTimeoutOrNull(windowDeadlineMillis) { pollWindow(position) }?.let { return it }
            if (repairing) continue
            val waitedMs = (System.nanoTime() - started) / NANOS_PER_MILLI
            if (!(renewingToken || serverUnavailable) || waitedMs >= tokenRenewalWaitMillis) return null
        }
    }

    // The server starts fetching on prefetch; asking again while it is already filling makes it reposition and
    // restart, so prefetch is sent once per wait and repeated only when the server reports it went idle.
    private suspend fun pollWindow(position: () -> WindowPosition): PlaybackWindow? {
        var reported = false
        var requested = false
        repeat(maxPolls) {
            val (positionMs, ranges) = position()
            val body = windowRequest(positionMs, ranges)
            try {
                if (!reported) {
                    api.position(session.sessionId, body)
                    reported = true
                }
                if (!requested) {
                    api.prefetch(session.sessionId, body)
                    requested = true
                }
                val window = api.segments(session.sessionId, body)
                serverUnavailable = false
                if (window.ready) {
                    youtubeRepair.value = false
                    return mapper.map(window, session, lastWindow).also { lastWindow = it }
                }
                renewingToken = window.blockedBy == TOKEN_SESSION_RENEWAL
                if (recover(window, positionMs)) {
                    reported = false
                    requested = false
                } else {
                    if (window.status == IDLE) requested = false
                    delay(retryDelay(window))
                }
            } catch (failure: ApiException) {
                when {
                    failure.failure.refusedByYoutube -> throw failure
                    isSessionLost(failure) && session.canRecover() -> createFreshSession(positionMs)
                    // A server that answers 5xx for a moment, or a dropped connection, is waited out within the window
                    // deadline like a window that is not ready yet: the buffer keeps playing instead of a full reload.
                    isTransient(failure) -> {
                        serverUnavailable = true
                        delay(transientDelay(failure))
                    }
                    else -> throw failure
                }
                reported = false
                requested = false
            }
        }
        return null
    }

    private suspend fun recover(window: SabrWindowDto, positionMs: Long): Boolean {
        val spent = window.recoveryAction == RETRY_FRESH_SESSION && !session.canRecover()
        if (window.terminalError != null && (window.recoveryAction == null || spent)) {
            throw ApiException(ApiFailure(FailureCategory.Server, null, window.terminalError, "Playback failed on the server", null))
        }
        if (window.recoveryAction == RETRY_FRESH_SESSION && session.canRecover()) {
            createFreshSession(positionMs)
            return true
        }
        return false
    }

    private suspend fun createFreshSession(positionMs: Long) {
        var refused = repairing
        val created = afterRepair(onWait = { refused = true }) { api.createSession(session.videoId, sessionRequest(positionMs)) }
        session.adopt(created, replacement = !refused)
    }

    // Once the video plays, a repair is waited out here, so the player keeps its buffer and its last picture. Before
    // that, the opening screen waits.
    private suspend fun <T> afterRepair(onWait: () -> Unit = {}, call: suspend () -> T): T {
        if (lastWindow == null) return call()
        val answer = throughYoutubeRepair(
            onWait = {
                repairing = true
                youtubeRepair.value = true
                onWait()
            },
            call,
        )
        repairing = false
        return answer
    }

    private fun isSessionLost(failure: ApiException): Boolean =
        failure.failure.category == FailureCategory.NotFound || failure.failure.category == FailureCategory.Gone

    private fun sessionRequest(positionMs: Long) = SabrSessionRequest(
        videoItag = session.tuple.videoItag,
        audioItag = session.tuple.audioItag,
        audioTrackId = session.tuple.audioTrackId,
        startTimeMs = positionMs,
        playerTimeMs = positionMs,
        isLive = session.live,
    )

    private fun windowRequest(positionMs: Long, ranges: List<PlaybackBufferedRange>) = SabrWindowRequest(
        generation = session.generation,
        playerTimeMs = positionMs,
        videoItag = session.tuple.videoItag,
        audioItag = session.tuple.audioItag,
        audioTrackId = session.tuple.audioTrackId,
        bufferedRanges = ranges.mapNotNull { range ->
            range.trackId.toIntOrNull()?.let {
                SabrBufferedRangeDto(it, range.startPositionUs / MICROS_PER_MILLI, range.endPositionUs / MICROS_PER_MILLI)
            }
        },
    )

    // Only an HTTP answer or the network: a terminal error of the window carries no status and is final.
    private fun isTransient(failure: ApiException): Boolean = when (failure.failure.category) {
        FailureCategory.Network, FailureCategory.RateLimited -> true
        FailureCategory.Server -> failure.failure.status in TRANSIENT_STATUSES
        else -> false
    }

    private fun transientDelay(failure: ApiException): Long =
        (failure.failure.retryAfterMillis ?: TRANSIENT_RETRY_MS).coerceIn(MIN_RETRY_MS, MAX_RETRY_MS)

    private fun retryDelay(window: SabrWindowDto): Long =
        (window.retryAfterMs ?: DEFAULT_RETRY_MS).coerceIn(MIN_RETRY_MS, MAX_RETRY_MS)

    private companion object {
        const val MAX_POLLS = 60
        const val WINDOW_DEADLINE_MILLIS = 20_000L
        const val MICROS_PER_MILLI = 1_000L
        const val DEFAULT_RETRY_MS = 300L
        const val MIN_RETRY_MS = 150L
        const val MAX_RETRY_MS = 2_000L
        const val RETRY_FRESH_SESSION = "retry_fresh_session"
        const val TOKEN_SESSION_RENEWAL = "token_session_renewal"
        const val TOKEN_RENEWAL_WAIT_MILLIS = 60_000L
        const val NANOS_PER_MILLI = 1_000_000L
        const val IDLE = "idle"
        const val TRANSIENT_RETRY_MS = 1_000L
        val TRANSIENT_STATUSES = setOf(500, 502, 503, 504)
    }
}

private data class WindowPosition(val positionMs: Long, val ranges: List<PlaybackBufferedRange>)
