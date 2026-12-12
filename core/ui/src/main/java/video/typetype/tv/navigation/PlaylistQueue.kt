package video.typetype.tv.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import video.typetype.tv.data.Video

data class QueuePage(val videos: List<Video>, val next: String?)

// The videos of a playlist played one after the other, in its order or shuffled once, as the web plays a list. The
// rest of a long playlist comes a page at a time, once the video playing is close to the last one loaded.
class PlaylistQueue(
    first: List<Video>,
    private var cursor: String? = null,
    private val loadPage: (suspend (String) -> QueuePage)? = null,
    shuffleSeed: Long? = null,
) {
    private val random = shuffleSeed?.let(::Random)
    private val loading = Mutex()

    var videos by mutableStateOf(arrange(first.distinctBy { it.id }))
        private set

    operator fun contains(id: String): Boolean = videos.any { it.id == id }

    fun upcoming(currentId: String): List<Video> {
        val index = videos.indexOfFirst { it.id == currentId }
        return if (index < 0) emptyList() else videos.subList(index + 1, videos.size)
    }

    fun previous(currentId: String): Video? {
        val index = videos.indexOfFirst { it.id == currentId }
        return if (index > 0) videos[index - 1] else null
    }

    suspend fun loadAhead(currentId: String) {
        val load = loadPage ?: return
        loading.withLock {
            val from = cursor ?: return
            val index = videos.indexOfFirst { it.id == currentId }
            if (index < 0 || index < videos.size - AHEAD) return
            val page = try {
                load(from)
            } catch (error: IOException) {
                // The cursor stays: the next video asks for the page again.
                return
            }
            val known = videos.mapTo(HashSet()) { it.id }
            videos = videos + arrange(page.videos.filter { known.add(it.id) })
            cursor = page.next.takeIf { page.videos.isNotEmpty() }
        }
    }

    private fun arrange(chunk: List<Video>): List<Video> = random?.let { chunk.shuffled(it) } ?: chunk

    private companion object {
        const val AHEAD = 10
    }
}

fun PlaylistQueue.start(play: (Video, PlaylistQueue) -> Unit) {
    videos.firstOrNull()?.let { play(it, this) }
}
