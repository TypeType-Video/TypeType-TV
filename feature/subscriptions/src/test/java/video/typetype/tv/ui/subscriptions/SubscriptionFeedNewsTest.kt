package video.typetype.tv.ui.subscriptions

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.MockCatalog
import video.typetype.tv.data.SubscriptionFeedPage
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.data.net.FailureCategory
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SubscriptionFeedNewsTest {
    private val all = MockCatalog.all
    private val old = all.drop(2).take(4)
    private val fresh = all.take(6)
    private val asked = mutableListOf<String?>()
    private var answer: (String?) -> SubscriptionFeedPage = { SubscriptionFeedPage(old, null) }

    private fun TestScope.feed() = SubscriptionFeed({ currentTime }) { page ->
        asked += page
        answer(page)
    }

    private fun TestScope.watch(feed: SubscriptionFeed) = backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { feed.watch() }

    @Test
    fun newerVideosWaitAsideUntilTheViewerAsks() = runTest {
        val feed = feed()
        answer = { SubscriptionFeedPage(old, null, refreshing = true) }
        feed.load()
        watch(feed)
        answer = { SubscriptionFeedPage(fresh, "p2") }
        advanceTimeBy(3_001)
        runCurrent()

        assertEquals(old, feed.videos)
        assertEquals(FeedNews(2, more = false), feed.news)

        feed.showNews()
        assertEquals(fresh, feed.videos)
        assertNull(feed.news)
    }

    @Test
    fun aFeedServerFinishedIsAskedAgainOnlyTwelveMinutesLater() = runTest {
        val feed = feed()
        feed.load()
        watch(feed)
        advanceTimeBy(11 * 60_000L)
        runCurrent()
        assertEquals(1, asked.size)

        advanceTimeBy(61_000)
        runCurrent()
        assertEquals(2, asked.size)
        assertNull(feed.news)
    }

    @Test
    fun aFeedThatFailedIsNotWatched() = runTest {
        val feed = feed()
        answer = { throw IOException("offline") }
        feed.load()

        assertTrue(watch(feed).isCompleted)
        assertEquals(1, asked.size)
    }

    @Test
    fun comingBackToTheFeedChecksAtOnce() = runTest {
        val feed = feed()
        feed.load()
        advanceTimeBy(8 * 60 * 60_000L)
        answer = { SubscriptionFeedPage(all.take(2), "p2") }
        watch(feed)
        runCurrent()

        assertEquals(FeedNews(2, more = true), feed.news)
    }

    @Test
    fun aFailedCheckKeepsTheFeedAndDoesNotInsist() = runTest {
        val feed = feed()
        feed.load()
        advanceTimeBy(120_000)
        answer = { throw IOException("down") }
        watch(feed)
        advanceTimeBy(11 * 60_000L)
        runCurrent()

        assertEquals(old, feed.videos)
        assertEquals(2, asked.size)
    }

    @Test
    fun aVideoHiddenMeanwhileIsNotNews() = runTest {
        val feed = feed()
        feed.load()
        advanceTimeBy(120_000)
        answer = { SubscriptionFeedPage(old, null) }
        watch(feed)
        runCurrent()
        feed.remove(old.first())

        assertNull(feed.news)
    }

    @Test
    fun pagingGoesOnFromTheNewListWhenServerForgotTheOldOne() = runTest {
        val feed = feed()
        answer = { SubscriptionFeedPage(old, "gone") }
        feed.load()
        answer = { page ->
            when (page) {
                null -> SubscriptionFeedPage(fresh, "n2")
                "n2" -> SubscriptionFeedPage(old.takeLast(1), "n3")
                "n3" -> SubscriptionFeedPage(all.drop(6).take(2), null)
                else -> throw ApiException(ApiFailure(FailureCategory.Server, 409, "subscription_feed_stale_generation", "gone", null))
            }
        }
        feed.loadMore()
        assertEquals(FeedNews(2, more = false), feed.news)
        feed.loadMore()

        assertEquals(old + all.drop(6).take(2), feed.videos)
        assertEquals(listOf(null, "gone", null, "n2", "n3"), asked)
    }
}
