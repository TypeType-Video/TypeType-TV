package video.typetype.tv.ui.subscriptions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import video.typetype.tv.data.ChannelSummary
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.SubscriptionFeedPage
import video.typetype.tv.data.SubscriptionGroup
import video.typetype.tv.ui.util.tryLoad

class SubscriptionsSession(private val repository: ContentRepository) {
    val feedWait get() = repository.feedWait

    var restoreId by mutableStateOf<String?>(null)

    var channel by mutableStateOf<ChannelSummary?>(null)
        private set

    var channels by mutableStateOf(SubscribedChannels(repository))
        private set

    var groups by mutableStateOf<List<SubscriptionGroup>>(emptyList())
        private set

    var group by mutableStateOf<SubscriptionGroup?>(null)
        private set

    var ungrouped by mutableStateOf(false)
        private set

    suspend fun loadGroups() {
        val current = tryLoad({}) { repository.subscriptionGroups() } ?: return
        groups = current
        if (current.isEmpty() && ungrouped) selectGroup(null)
        group?.let { selected ->
            val updated = current.find { it.id == selected.id }
            if (updated == null) selectGroup(null) else group = updated
        }
    }

    private var groupFeed by mutableStateOf<SubscriptionFeed?>(null)
    private var everything by mutableStateOf(allFeed())
    private var channelFeed by mutableStateOf<SubscriptionFeed?>(null)

    val feed: SubscriptionFeed get() = channelFeed ?: groupFeed ?: everything

    // A channel's own page is read once; only the feeds are kept up to date while they are on screen.
    val watched: Boolean get() = channelFeed == null

    fun selectGroup(group: SubscriptionGroup?, ungrouped: Boolean = false) {
        if (group?.id == this.group?.id && ungrouped == this.ungrouped && channel == null) return
        this.group = group
        this.ungrouped = ungrouped
        channel = null
        channelFeed = null
        restoreId = null
        groupFeed = selectedFeed(group, ungrouped)
    }

    fun select(channel: ChannelSummary?) {
        if (channel?.url == this.channel?.url) return
        this.channel = channel
        restoreId = null
        channelFeed = channel?.let { chosen ->
            SubscriptionFeed { page -> repository.channel(chosen.url, page).let { SubscriptionFeedPage(it.videos, it.nextPage) } }
        }
    }

    fun refresh() {
        restoreId = null
        channel = null
        channelFeed = null
        groupFeed = selectedFeed(group, ungrouped)
        everything = allFeed()
        channels = SubscribedChannels(repository)
    }

    private fun selectedFeed(group: SubscriptionGroup?, ungrouped: Boolean): SubscriptionFeed? =
        if (group != null || ungrouped) {
            SubscriptionFeed { page -> repository.subscriptionFeed(page, group?.id, ungrouped) }
        } else null

    private fun allFeed() = SubscriptionFeed { page -> repository.subscriptionFeed(page) }
}
