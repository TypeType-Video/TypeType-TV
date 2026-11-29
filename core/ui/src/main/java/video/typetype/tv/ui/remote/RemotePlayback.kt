package video.typetype.tv.ui.remote

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import video.typetype.tv.data.RemoteVideo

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
