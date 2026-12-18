package video.typetype.tv.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

interface SubscriptionsRepository {
    // Set while a feed is asked for and the server is still building it.
    val feedWait: StateFlow<FeedWait?> get() = NoFeedWait

    suspend fun subscriptionFeed(page: String? = null, groupId: String? = null, ungrouped: Boolean = false): SubscriptionFeedPage

    suspend fun subscriptionGroups(): List<SubscriptionGroup>

    suspend fun subscribedChannels(): List<ChannelSummary>
}

private val NoFeedWait = MutableStateFlow<FeedWait?>(null)

data class SubscriptionGroup(val id: String, val name: String)

// Server answers the feed it has and says it is refreshing while it looks for newer videos behind.
data class SubscriptionFeedPage(val videos: List<Video>, val nextPage: String?, val refreshing: Boolean = false)
