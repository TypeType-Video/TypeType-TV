package video.typetype.tv.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import video.typetype.tv.data.PresenceReport
import video.typetype.tv.data.PresenceSink
import video.typetype.tv.data.Video

private const val PRESENCE_INTERVAL_MILLIS = 15_000L

@Composable
fun ReportPresence(video: Video?, live: Boolean, player: Player, repository: PresenceSink) {
    if (video == null) return
    DisposableEffect(video.id, live, player) {
        fun progress(positionMs: Long = player.position(), paused: Boolean = !player.playWhenReady) =
            PresenceReport.Progress(video, positionMs, paused, live, player.playbackParameters.speed)
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    repository.reportPresence(
                        PresenceReport.Started(video, player.position(), paused = false, live, player.playbackParameters.speed),
                    )
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                repository.reportPresence(progress(paused = !playWhenReady))
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                repository.reportPresence(progress(positionMs = newPosition.positionMs))
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                repository.reportPresence(progress())
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            repository.reportPresence(PresenceReport.Stopped)
        }
    }
    LaunchedEffect(video.id, live, player) {
        while (true) {
            delay(PRESENCE_INTERVAL_MILLIS)
            repository.reportPresence(
                PresenceReport.Progress(video, player.position(), !player.playWhenReady, live, player.playbackParameters.speed),
            )
        }
    }
}

private fun Player.position(): Long = currentPosition.coerceAtLeast(0L)
