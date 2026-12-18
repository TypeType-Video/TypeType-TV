package video.typetype.tv.ui.subscriptions

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import video.typetype.tv.data.SubscriptionFeedPage
import video.typetype.tv.data.Video
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.ui.util.UiMessage
import video.typetype.tv.ui.util.tryLoad
import java.io.IOException

@Stable
class SubscriptionFeed(
    private val clock: () -> Long = System::currentTimeMillis,
    private val load: suspend (page: String?) -> SubscriptionFeedPage,
) {
    var videos by mutableStateOf<List<Video>?>(null)
        private set

    var failure by mutableStateOf<UiMessage?>(null)
        private set

    var loadingMore by mutableStateOf(false)
        private set

    // The newer first page, kept aside until the viewer asks for it: the list never moves under them.
    private var newer by mutableStateOf<SubscriptionFeedPage?>(null)

    val news: FeedNews? by derivedStateOf {
        newer?.let { page ->
            val known = videos.orEmpty().mapTo(HashSet()) { it.id }
            val count = page.videos.count { it.id !in known }
            if (count == 0) null else FeedNews(count, more = count == page.videos.size && page.nextPage != null)
        }
    }

    private var nextPage: String? = null
    private var refreshing = false
    private var checkedAtMillis = 0L

    suspend fun load() {
        if (videos != null) return
        failure = null
        val first = tryLoad({ failure = it }) { load(null) } ?: return
        checked(first)
        nextPage = first.nextPage
        videos = first.videos
    }

    // Looks for newer videos while the feed is on screen: at once when the viewer comes back to it, every few seconds
    // while Server refreshes it, then at the rhythm Server refreshes it.
    suspend fun watch() {
        while (true) {
            val age = clock() - checkedAtMillis
            delay(
                when {
                    refreshing -> POLL_MILLIS
                    age in 0 until COMING_BACK_MILLIS -> CHECK_MILLIS - age
                    else -> 0
                },
            )
            check()
        }
    }

    private suspend fun check() {
        if (videos == null) return
        try {
            checked(load(null).also { newer = it })
        } catch (_: IOException) {
            refreshing = false
            checkedAtMillis = clock()
        }
    }

    private fun checked(page: SubscriptionFeedPage) {
        refreshing = page.refreshing
        checkedAtMillis = clock()
    }

    fun showNews() {
        val page = newer ?: return
        newer = null
        nextPage = page.nextPage
        videos = page.videos
    }

    // Drops a video the viewer hid and answers the one that took its place, for the focus.
    fun remove(video: Video): Video? {
        val current = videos ?: return null
        val index = current.indexOfFirst { it.id == video.id }
        if (index < 0) return null
        val remaining = current - current[index]
        videos = remaining
        newer = newer?.let { page -> page.copy(videos = page.videos.filter { it.id != video.id }) }
        return remaining.getOrNull(index.coerceAtMost(remaining.lastIndex))
    }

    suspend fun loadMore() {
        if (nextPage == null || videos == null || loadingMore) return
        loadingMore = true
        try {
            var added = 0
            while (added == 0) {
                val more = load(nextPage ?: break)
                // Read once the page is here: the viewer may have hidden a video meanwhile.
                val current = videos.orEmpty()
                val known = current.mapTo(HashSet()) { it.id }
                nextPage = more.nextPage
                videos = current + more.videos.filter { known.add(it.id) }
                added = videos.orEmpty().size - current.size
            }
        } catch (error: ApiException) {
            if (error.failure.code == STALE_CODE) restart()
        } catch (_: IOException) {
            // The feed keeps what it has; reaching the end again retries the same page.
        } finally {
            loadingMore = false
        }
    }

    // Server forgot the list these pages belong to. The next page is looked for from the start of the new one, past
    // the videos already shown.
    private suspend fun restart() {
        try {
            val first = load(null)
            checked(first)
            newer = first
            nextPage = first.nextPage
        } catch (_: IOException) {
            // Reaching the end again starts over.
        }
    }

    private companion object {
        const val STALE_CODE = "subscription_feed_stale_generation"
        const val POLL_MILLIS = 3_000L
        const val COMING_BACK_MILLIS = 60_000L
        const val CHECK_MILLIS = 12 * 60_000L
    }
}

data class FeedNews(val count: Int, val more: Boolean)
