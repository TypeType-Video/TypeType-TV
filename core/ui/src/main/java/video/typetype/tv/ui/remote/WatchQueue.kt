package video.typetype.tv.ui.remote

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import video.typetype.tv.data.Video

// The videos a phone queued on this TV: they play before the rest of a playlist and before the related videos.
class WatchQueue {
    private val queued = mutableStateListOf<Video>()

    val videos: List<Video> get() = queued

    fun add(video: Video, next: Boolean) {
        queued.removeAll { it.id == video.id }
        if (next) queued.add(0, video) else queued.add(video)
    }

    fun started(id: String) {
        queued.removeAll { it.id == id }
    }
}

val LocalWatchQueue = staticCompositionLocalOf<WatchQueue?> { null }
