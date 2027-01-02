package video.typetype.tv.data

import kotlinx.coroutines.flow.Flow

interface ContentRepository : VideoActivityRepository, PresenceSink, SubscriptionsRepository {
    suspend fun home(services: Set<VideoService> = ContentSource.extractors.toSet(), refresh: Boolean = false): HomeContent

    // One of the rows HomeContent.later names, or null when it has nothing for these services.
    suspend fun homeShelf(id: String, services: Set<VideoService>): Shelf? = null

    // The recommender rows again (null cursor) or their next slice; only asked when the home has recommender rows.
    suspend fun recommendedRows(cursor: String?, services: Set<VideoService> = ContentSource.extractors.toSet()): RecommendedPage =
        RecommendedPage(emptyList(), null)

    suspend fun video(id: String): Video?

    suspend fun prewarm(videoId: String)

    suspend fun related(id: String): List<Video>

    val searchSources: List<ContentSource> get() = ContentSource.extractors

    suspend fun pluginServices(): List<PluginService> = emptyList()

    suspend fun homePluginServices(): List<PluginService> = emptyList()

    val twitchAccount: TwitchAccountLink? get() = null

    suspend fun search(
        query: String,
        source: VideoService = ContentSource.YouTube,
        kind: SearchKind = SearchKind.Videos,
        page: String? = null,
    ): SearchResults

    // The page a b23.tv share link leads to.
    suspend fun followShortLink(code: String): String? = null

    suspend fun libraryTabs(): List<LibrarySection>

    suspend fun library(section: LibrarySection): List<Video>

    suspend fun searchIdeas(): List<String>

    suspend fun searchSuggestions(query: String, source: VideoService): List<String> = emptyList()

    suspend fun searchTrending(source: VideoService): List<Video> = emptyList()

    suspend fun settings(): List<SettingsGroup>

    suspend fun startupPreferences(): StartupPreferences

    suspend fun saveCaptionStyles(styles: CaptionStyles)

    suspend fun playbackSetup(videoId: String): PlaybackSetup

    suspend fun updateSetting(id: String, value: String)

    suspend fun markNotificationsRead()

    suspend fun isChannelBlocked(url: String): Boolean

    suspend fun blockChannel(channel: Channel)

    suspend fun unblockChannel(url: String)

    suspend fun isVideoBlocked(url: String): Boolean

    suspend fun blockVideo(video: Video)

    suspend fun unblockVideo(url: String)

    suspend fun bulletComments(videoUrl: String): List<BulletComment>

    fun liveChat(videoUrl: String): Flow<LiveChatEvent>

    suspend fun liveTab(): LiveContent = LiveContent(emptyList())

    // One of the rows LiveContent.later names or the row of a plugin service, or null when it has nothing to show.
    suspend fun liveShelf(id: String): Shelf? = null

    // Videos or Live; the Playlists tab has its own call below. A query searches the channel's videos instead.
    suspend fun channel(
        url: String,
        page: String? = null,
        tab: ChannelTab = ChannelTab.Videos,
        sort: ChannelSort? = null,
        query: String? = null,
    ): ChannelPage

    suspend fun channelPlaylists(url: String, page: String? = null): ChannelPlaylists

    suspend fun publicPlaylist(url: String, page: String? = null): PublicPlaylistPage

    suspend fun channelPodcasts(channelUrl: String): List<PublicPlaylist>

    suspend fun podcastEpisodes(url: String, page: String? = null): PublicPlaylistPage

    suspend fun savedPlaylists(): List<SavedPlaylist>

    suspend fun savePlaylist(url: String)

    suspend fun removeSavedPlaylist(id: String)

    suspend fun comments(videoUrl: String, page: String? = null): CommentsPage

    suspend fun commentReplies(videoUrl: String, repliesPage: String): CommentsPage

    suspend fun translateComment(text: String, language: String): String
}
