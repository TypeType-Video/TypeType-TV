package video.typetype.tv.data

interface SubscriptionsRepository {
    suspend fun subscriptionFeed(page: String? = null, groupId: String? = null, ungrouped: Boolean = false): SubscriptionFeedPage

    suspend fun subscriptionGroups(): List<SubscriptionGroup>

    suspend fun subscribedChannels(): List<ChannelSummary>
}

data class SubscriptionGroup(val id: String, val name: String)

// Server answers the feed it has and says it is refreshing while it looks for newer videos behind.
data class SubscriptionFeedPage(val videos: List<Video>, val nextPage: String?, val refreshing: Boolean = false)
