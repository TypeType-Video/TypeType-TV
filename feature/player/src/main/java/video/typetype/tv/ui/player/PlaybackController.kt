package video.typetype.tv.ui.player

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlaybackException
import java.io.IOException
import kotlin.math.abs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import video.typetype.tv.data.VideoTier
import video.typetype.tv.resources.R
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.PlaybackSetup
import video.typetype.tv.data.Video
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.data.net.Connectivity
import video.typetype.tv.data.net.refusedByYoutube
import video.typetype.tv.data.net.repairDelayMillis
import video.typetype.tv.playback.PlaybackProvider
import video.typetype.tv.playback.PlaybackRequests
import video.typetype.tv.playback.PlayerHandle
import video.typetype.tv.playback.StartupTrace
import video.typetype.tv.ui.util.UiMessage
import video.typetype.tv.ui.util.describePluginFailure
import video.typetype.tv.ui.util.describeYoutubeBlock

sealed interface PlaybackPhase {
    data object Opening : PlaybackPhase

    data class Playing(val handle: PlayerHandle) : PlaybackPhase

    data class Reconnecting(val attempt: Int, val offline: Boolean = false) : PlaybackPhase

    // canStartOver: the failed open resumed away from the start, which may still play.
    data class Failed(val message: UiMessage, val canStartOver: Boolean = false) : PlaybackPhase
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Stable
class PlaybackController(
    private val context: Context,
    private val videoId: String,
    private val repository: ContentRepository,
    private val provider: PlaybackProvider,
    private val connectivity: Connectivity,
    private val choices: PlayerChoices,
    private val scope: CoroutineScope,
    private val policy: RecoveryPolicy = RecoveryPolicy(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val main: CoroutineDispatcher = Dispatchers.Main.immediate,
    fromStart: Boolean = false,
) {
    var phase by mutableStateOf<PlaybackPhase>(PlaybackPhase.Opening)
        private set

    var setup by mutableStateOf(PlaybackSetup())
        private set

    var video by mutableStateOf<Video?>(null)
        private set

    var qualityCap by mutableStateOf<Int?>(null)
        private set

    var repairing by mutableStateOf(false)
        private set

    var openings by mutableIntStateOf(0)
        private set

    private var audioTrack: String? = null
    private var setupLoaded = false
    private var resumeFromMs: Long? = if (fromStart) 0L else null
    private var openedAtMs = 0L
    private var job: Job? = null
    private var inPlaceAttempts = 0
    private var lostSessionAtMs: Long? = null

    fun start() = launch()

    // A quality chosen by the viewer is kept; only Auto steps down when the box cannot keep up.
    private var chosenQuality = false

    fun setQuality(cap: Int?) {
        qualityCap = cap
        chosenQuality = cap != null
        val live = (phase as? PlaybackPhase.Playing)?.handle?.takeIf { it.adaptsInPlace }
        if (live != null) {
            live.capVideoHeight(cap)
            return
        }
        resumeFromCurrent()
        launch()
    }

    fun setAudioTrack(id: String) {
        audioTrack = id
        resumeFromCurrent()
        launch()
    }

    fun retry() {
        lostSessionAtMs = null
        phase = PlaybackPhase.Opening
        launch()
    }

    fun startOver() {
        resumeFromMs = 0L
        phase = PlaybackPhase.Opening
        launch()
    }

    fun onPlayerError(failed: PlayerHandle, error: PlaybackException? = null) {
        val current = phase as? PlaybackPhase.Playing ?: return
        if (current.handle !== failed) return
        if (error != null && recoverDecoder(failed, error)) return
        if (error != null && PlaybackFailureClassifier.isNetwork(error) && inPlaceAttempts < MAX_IN_PLACE_ATTEMPTS) {
            prepareAgain(failed)
            return
        }
        resumeFromMs = failed.player.currentPosition.coerceAtLeast(0L)
        failed.release()
        error?.let(PlaybackFailureClassifier::youtubeRefusal)?.let { refusal ->
            phase = if (refusal.recovering) PlaybackPhase.Opening else PlaybackPhase.Failed(failureMessage(ApiException(refusal)))
            if (refusal.recovering) launch()
            return
        }
        val liveOverSabr = failed.isLive && !failed.adaptsInPlace
        if (liveOverSabr) provider.liveSabrFailed(videoId)
        val verdict = error?.takeUnless { liveOverSabr }?.let { PlaybackFailureClassifier.classify(it) }
        if (verdict is PlaybackVerdict.Permanent && sessionMayBeLost(verdict.status)) {
            // Only YouTube opens a session from the stream already read; the others hold addresses that expire.
            setupLoaded = ContentSource.of(videoId) == ContentSource.YouTube
            phase = PlaybackPhase.Opening
            launch()
            return
        }
        if (verdict is PlaybackVerdict.Permanent) {
            phase = PlaybackPhase.Failed(UiMessage(R.string.player_error_rejected, verdict.requestId))
            return
        }
        phase = PlaybackPhase.Reconnecting(0, offline = !connectivity.online.value)
        launch()
    }

    // A server that restarted no longer knows the session of a prepared or playing video, and a new one goes on at the
    // same place. A second refusal there is final.
    private fun sessionMayBeLost(status: Int): Boolean {
        val here = resumeFromMs ?: 0L
        val again = lostSessionAtMs?.let { abs(here - it) < SAME_PLACE_MILLIS } == true
        lostSessionAtMs = here
        return status in LOST_SESSION_STATUSES && !again
    }

    // A decoder that fails while playing fails again on the same picture. The box first sets the codec aside and
    // opens the video again in another one; when there is no other codec, it opens one quality lower and stays there
    // for the rest of this video.
    private fun recoverDecoder(failed: PlayerHandle, error: PlaybackException): Boolean {
        if (failed.adaptsInPlace || !PlaybackFailureClassifier.isDecoder(error)) return false
        // The player forgets its format once the renderer failed; the error keeps the one that was playing.
        val format = (error as? ExoPlaybackException)?.rendererFormat ?: failed.player.videoFormat
        val otherCodec = format?.sampleMimeType?.let(provider::decoderFailed) == true
        if (!otherCodec) {
            val failedHeight = format?.let { VideoTier.of(it.width, it.height) }?.takeIf { it > 0 } ?: qualityCap ?: failed.heights.maxOrNull() ?: return false
            qualityCap = QualitySteps.below(failed.heights, failedHeight) ?: return false
        }
        resumeFromMs = failed.player.currentPosition.coerceAtLeast(0L)
        failed.release()
        phase = PlaybackPhase.Reconnecting(0, offline = false)
        launch()
        return true
    }

    // Reopening costs the viewer a reload, so a box that drops frames is stepped down once per video at most.
    private var steppedForFrames = false

    fun framesStruggling(handle: PlayerHandle) {
        if (chosenQuality || steppedForFrames || handle.adaptsInPlace || (phase as? PlaybackPhase.Playing)?.handle !== handle) return
        steppedForFrames = true
        val playing = handle.player.videoFormat?.let { VideoTier.of(it.width, it.height) }?.takeIf { it > 0 } ?: return
        qualityCap = QualitySteps.below(handle.heights, playing) ?: return
        resumeFromCurrent()
        launch()
    }

    private fun prepareAgain(handle: PlayerHandle) {
        inPlaceAttempts++
        job?.cancel()
        job = scope.launch(main) {
            if (connectivity.online.value) {
                delay(policy.delayMillis(inPlaceAttempts))
            } else {
                withTimeoutOrNull(policy.windowMillis) { connectivity.online.first { it } }
            }
            if ((phase as? PlaybackPhase.Playing)?.handle === handle) handle.player.prepare()
        }
    }

    fun release() {
        job?.cancel()
        (phase as? PlaybackPhase.Playing)?.handle?.release()
    }

    private fun resumeFromCurrent() {
        (phase as? PlaybackPhase.Playing)?.handle?.let { resumeFromMs = it.player.currentPosition.coerceAtLeast(0L) }
    }

    private fun launch() {
        job?.cancel()
        val previous = (phase as? PlaybackPhase.Playing)?.handle
        repairing = false
        openings++
        job = scope.launch(main) {
            previous?.player?.pause()
            connect()
            previous?.release()
        }
    }

    private suspend fun connect() {
        var startedAt = clock()
        var attempt = 0
        while (true) {
            try {
                val opened = withTimeoutOrNull(policy.attemptTimeoutMillis) { openOnce() } ?: throw AttemptTimedOut()
                phase = PlaybackPhase.Playing(opened)
                opened.player.addListener(recoveredListener)
                resumeFromMs = null
                return
            } catch (failure: IOException) {
                val refusal = (failure as? ApiException)?.failure?.takeIf { it.recovering }
                if (refusal != null) {
                    awaitRepair(refusal)
                    attempt = 0
                    startedAt = clock()
                    continue
                }
                attempt++
                val refused = (failure as? ApiException)?.failure?.code == RESUME_REFUSED
                if (refused || !policy.isRecoverable(failure) || policy.isExhausted(clock() - startedAt)) {
                    phase = PlaybackPhase.Failed(failureMessage(failure), canStartOver = openedAtMs > 0 && (failure as? ApiException)?.failure?.refusedByYoutube != true)
                    return
                }
                if (!repairing || !connectivity.online.value) phase = PlaybackPhase.Reconnecting(attempt, offline = !connectivity.online.value)
                waitBeforeRetry(attempt, startedAt)
            }
        }
    }

    // The setup read while YouTube refuses the server has no stream: read again, it brings back the captions, the
    // sponsor segments and the manifest of a live.
    private suspend fun awaitRepair(refusal: ApiFailure) {
        repairing = true
        setupLoaded = setup.stream != null
        if (phase !is PlaybackPhase.Playing) phase = PlaybackPhase.Opening
        delay(refusal.repairDelayMillis)
    }

    private suspend fun openOnce(): PlayerHandle {
        val trace = StartupTrace("open")
        if (!setupLoaded) {
            setup = repository.playbackSetup(videoId)
            setupLoaded = true
            trace.step("setup")
        }
        val loaded = setup
        val current = video ?: runCatching { repository.video(videoId) }.getOrNull()?.also { video = it }
        trace.step("video")
        val start = resumeFromMs ?: PlaybackRequests.resumeStart(repository, current)
        openedAtMs = start
        trace.step("resume")
        val request = PlaybackRequests.of(loaded, start, maxHeight = qualityCap, audioTrackId = audioTrack, trace = trace)
        return provider.open(context, videoId, request).also { choices.initialize(it, loaded.preferences) }
    }

    private suspend fun waitBeforeRetry(attempt: Int, startedAt: Long) {
        if (connectivity.online.value) {
            delay(policy.delayMillis(attempt))
            return
        }
        while (!connectivity.online.value && !policy.isExhausted(clock() - startedAt)) {
            withTimeoutOrNull(policy.maxDelayMillis) { connectivity.online.first { it } }
        }
    }

    private val recoveredListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_READY) return
            inPlaceAttempts = 0
            repairing = false
        }
    }

    private class AttemptTimedOut : IOException("Opening the stream took too long")

    private fun failureMessage(failure: IOException): UiMessage {
        val api = failure as? ApiException ?: return UiMessage(R.string.player_error_playback)
        describePluginFailure(api.failure)?.let { return it }
        describeYoutubeBlock(api.failure)?.let { return it }
        return if (!policy.isRecoverable(api) || api.failure.code == RESUME_REFUSED) {
            describePlaybackFailure(api)
        } else {
            UiMessage(R.string.player_error_playback, api.failure.requestId)
        }
    }

    private companion object {
        const val MAX_IN_PLACE_ATTEMPTS = 2
        const val SAME_PLACE_MILLIS = 10_000L
        val LOST_SESSION_STATUSES = setOf(404, 410)
        const val RESUME_REFUSED = "resume_refused"
    }
}
