package video.typetype.tv.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.media3.common.Player
import video.typetype.tv.data.RemoteVideo
import video.typetype.tv.data.Video
import video.typetype.tv.ui.remote.LocalRemotePlayback
import video.typetype.tv.ui.remote.RemotePlayback

@Composable
internal fun RemotePlaybackEffect(player: Player, state: PlayerUiState, session: PlayerSession, video: Video?) {
    val slot = LocalRemotePlayback.current ?: return
    DisposableEffect(slot, player, video) {
        val playback = object : RemotePlayback {
            override val video = video?.let { RemoteVideo(it.id, it.title, it.channel.name, it.thumbnailUrl) }
            override val positionMs get() = state.positionMillis
            override val durationMs get() = if (state.isLive) 0L else state.durationMillis
            // Still playing while it loads: a pause sent right after a skip must pause, not play.
            override val playing get() = player.playWhenReady &&
                (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)

            override fun play() = player.play()

            override fun pause() = player.pause()

            override fun seekTo(positionMs: Long) {
                if (!state.isLive) player.seekTo(positionMs.coerceIn(0L, state.durationMillis.coerceAtLeast(0L)))
            }

            override fun skip(deltaMs: Long) = session.seekBy(deltaMs)
        }
        slot.enter(playback)
        onDispose { slot.leave(playback) }
    }
}
