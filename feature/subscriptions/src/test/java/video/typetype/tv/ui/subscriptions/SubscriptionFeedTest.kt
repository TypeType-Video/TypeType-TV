package video.typetype.tv.ui.subscriptions

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import video.typetype.tv.data.ChannelSummary
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.MockContentRepository
import video.typetype.tv.data.MockCatalog
import video.typetype.tv.data.SubscriptionGroup
import video.typetype.tv.data.SubscriptionFeedPage
import video.typetype.tv.data.SubscriptionsRepository
import video.typetype.tv.data.Video
import java.io.IOException

class SubscriptionFeedTest {
    private val first = MockCatalog.all.take(3)
    private val second = MockCatalog.all.drop(2).take(3)

    private class Repository(private val pages: Map<String?, SubscriptionFeedPage>) : SubscriptionsRepository {
        val asked = mutableListOf<String?>()
        var failing = false

        override suspend fun subscriptionFeed(page: String?, groupId: String?, ungrouped: Boolean): SubscriptionFeedPage {
            asked += page
            if (failing) throw IOException("down")
            return pages.getValue(page)
        }

        override suspend fun subscriptionGroups(): List<SubscriptionGroup> = emptyList()

        override suspend fun subscribedChannels(): List<ChannelSummary> = emptyList()
    }

    private val repository = Repository(
        mapOf(null to SubscriptionFeedPage(first, "p2"), "p2" to SubscriptionFeedPage(second, null)),
    )
    private val feed = SubscriptionFeed { page -> repository.subscriptionFeed(page) }

    @Test
    fun refreshedGroupsReplaceTheOldListAndClearADeletedSelection() = runBlocking {
        val daily = SubscriptionGroup("daily", "Daily")
        val gaming = SubscriptionGroup("gaming", "Gaming")
        val repository = object : ContentRepository by MockContentRepository(0) {
            var current = listOf(daily, gaming)
            override suspend fun subscriptionGroups() = current
        }
        val session = SubscriptionsSession(repository)
        session.loadGroups()
        session.selectGroup(daily)

        repository.current = listOf(gaming.copy(name = "Games"))
        session.loadGroups()

        assertEquals(listOf(gaming.copy(name = "Games")), session.groups)
        assertNull(session.group)
        assertFalse(session.ungrouped)
    }

    @Test
    fun leavingAChannelAndRefreshingKeepTheChosenGroup() = runBlocking {
        val group = SubscriptionGroup("daily", "Daily")
        val mock = MockContentRepository(0)
        val repository = object : ContentRepository by mock {
            val requested = mutableListOf<String?>()
            override suspend fun subscriptionFeed(page: String?, groupId: String?, ungrouped: Boolean): SubscriptionFeedPage {
                requested += groupId
                return SubscriptionFeedPage(emptyList(), null)
            }
        }
        val session = SubscriptionsSession(repository)
        session.selectGroup(group)
        session.select(mock.subscribedChannels().first())
        session.select(null)
        session.feed.load()
        session.refresh()
        session.feed.load()

        assertEquals(group, session.group)
        assertEquals(listOf(group.id, group.id), repository.requested)
    }

    @Test
    fun deletingTheLastGroupClearsUngrouped() = runBlocking {
        val session = SubscriptionsSession(MockContentRepository(0))
        session.selectGroup(null, ungrouped = true)
        session.loadGroups()

        assertFalse(session.ungrouped)
    }

    @Test
    fun theNextPageAddsOnlyVideosNotShownYet() = runBlocking {
        feed.load()
        feed.loadMore()

        assertEquals((first + second).distinctBy { it.id }, feed.videos)
        assertEquals(listOf(null, "p2"), repository.asked)
    }

    @Test
    fun theLastPageStopsThePaging() = runBlocking {
        feed.load()
        feed.loadMore()
        feed.loadMore()

        assertEquals(2, repository.asked.size)
    }

    @Test
    fun aLoadedFeedIsNotFetchedAgain() = runBlocking {
        feed.load()
        feed.load()

        assertEquals(1, repository.asked.size)
    }

    @Test
    fun aHiddenVideoGivesItsPlaceToTheNextOne() = runBlocking {
        feed.load()

        assertEquals(first[1], feed.remove(first[0]))
        assertEquals(first[1], feed.remove(first[2]))
        assertNull(feed.remove(first[1]))
        assertEquals(emptyList<Video>(), feed.videos)
    }

    @Test
    fun aFailedFirstPageShowsTheFailureAndCanBeRetried() = runBlocking {
        repository.failing = true
        feed.load()
        assertNull(feed.videos)
        assertNotNull(feed.failure)

        repository.failing = false
        feed.load()
        assertEquals(first, feed.videos)
        assertNull(feed.failure)
    }

    @Test
    fun aFailedNextPageKeepsTheFeedAndRetriesTheSamePage() = runBlocking {
        feed.load()
        repository.failing = true
        feed.loadMore()
        assertEquals(first, feed.videos)
        assertFalse(feed.loadingMore)

        repository.failing = false
        feed.loadMore()
        assertEquals(listOf(null, "p2", "p2"), repository.asked)
    }
}
