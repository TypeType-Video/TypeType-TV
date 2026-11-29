package video.typetype.tv.ui.remote

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import video.typetype.tv.data.RemoteVideo

// The player on screen, as the phone remote sees it: it reads the position and drives playback through it.
interface RemotePlayback {
    val video: RemoteVideo?
    val positionMs: Long
    val durationMs: Long
    val playing: Boolean

    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun skip(deltaMs: Long)
}

// The player registers here while it shows and leaves when it goes; only the newest one is kept.
class RemotePlaybackSlot {
    var current by mutableStateOf<RemotePlayback?>(null)
        private set

    fun enter(playback: RemotePlayback) {
        current = playback
    }

    fun leave(playback: RemotePlayback) {
        if (current === playback) current = null
    }
}

val LocalRemotePlayback = staticCompositionLocalOf<RemotePlaybackSlot?> { null }
