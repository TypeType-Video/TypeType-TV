package video.typetype.tv.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import video.typetype.tv.ui.util.formatMillis
import kotlinx.coroutines.delay

@Stable
class PlayerUiState {
    var positionMillis by mutableLongStateOf(0L)
    var bufferedMillis by mutableLongStateOf(0L)
    var durationMillis by mutableLongStateOf(0L)
    var isPlaying by mutableStateOf(false)
    var isBuffering by mutableStateOf(true)
    var isEnded by mutableStateOf(false)
    var hasFirstFrame by mutableStateOf(false)
    var trackHeights by mutableStateOf(emptyList<Int>())
    var isLive by mutableStateOf(false)
    var liveOffsetMillis by mutableLongStateOf(0L)
    var videoAspect by mutableFloatStateOf(DEFAULT_ASPECT)
    val isOpening: Boolean get() = !hasFirstFrame && !isPlaying
}

const val DEFAULT_ASPECT = 16f / 9f

object LiveEdge {
    const val AT_EDGE_MILLIS = 3_000L
    private const val SABR_EDGE_MILLIS = 20_000L

    fun offsetMillis(reported: Long, windowMillis: Long): Long =
        if (reported == C.TIME_UNSET || reported < 0L) 0L else reported.coerceAtMost(windowMillis.coerceAtLeast(0L))

    // A recording in progress, or a live over SABR, has no wall clock to measure a live offset from, only its own
    // growing length.
    fun behindWindowEnd(positionMillis: Long, windowMillis: Long): Long = (windowMillis - positionMillis).coerceAtLeast(0L)

    // A live over SABR grows by a whole segment at a time and plays a few of them behind: that is still its edge.
    fun behindSabrEdge(positionMillis: Long, windowMillis: Long): Long =
        behindWindowEnd(positionMillis, windowMillis).takeIf { it > SABR_EDGE_MILLIS } ?: 0L

    fun position(positionMillis: Long, offsetMillis: Long, windowMillis: Long, live: Boolean): Long =
        if (live && windowMillis > 0L) (windowMillis - offsetMillis).coerceIn(0L, windowMillis) else positionMillis

    fun label(offsetMillis: Long): String? = if (offsetMillis > AT_EDGE_MILLIS) "-" + formatMillis(offsetMillis) else null
}

private const val POSITION_POLL_MILLIS = 200L

@Composable
fun rememberPlayerUiState(player: Player, recording: Boolean = false, liveOverSabr: Boolean = false): PlayerUiState {
    val state = remember(player) { PlayerUiState() }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                state.isPlaying = isPlaying
            }

            override fun onRenderedFirstFrame() {
                state.hasFirstFrame = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    state.videoAspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                state.trackHeights = tracks.groups
                    .filter { it.type == C.TRACK_TYPE_VIDEO }
                    .flatMap { group -> (0 until group.length).filter(group::isTrackSupported).map { group.getTrackFormat(it).height } }
                    .filter { it > 0 }
                    .distinct()
                    .sortedDescending()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // An error being recovered leaves the player idle: still show that playback is coming back.
                state.isBuffering = playbackState == Player.STATE_BUFFERING ||
                    playbackState == Player.STATE_IDLE && player.playerError != null
                state.isEnded = playbackState == Player.STATE_ENDED
                if (player.duration > 0L) state.durationMillis = player.duration
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player, recording, liveOverSabr) {
        while (true) {
            if (player.duration > 0L) state.durationMillis = player.duration
            state.isLive = player.isCurrentMediaItemLive
            state.bufferedMillis = player.bufferedPosition.coerceAtLeast(0L)
            val position = player.currentPosition.coerceAtLeast(0L)
            val offset = when {
                !state.isLive -> 0L
                recording -> LiveEdge.behindWindowEnd(position, state.durationMillis)
                liveOverSabr -> LiveEdge.behindSabrEdge(position, state.durationMillis)
                else -> LiveEdge.offsetMillis(player.currentLiveOffset, state.durationMillis)
            }
            state.liveOffsetMillis = offset
            state.positionMillis = LiveEdge.position(position, offset, state.durationMillis, state.isLive)
            delay(POSITION_POLL_MILLIS)
        }
    }
    return state
}
