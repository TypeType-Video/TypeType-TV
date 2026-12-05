package video.typetype.tv.data

import androidx.annotation.StringRes
import video.typetype.tv.resources.R

data class PublicPlaylist(
    val url: String,
    val title: String,
    val uploader: String,
    val count: Long,
    val thumbnailUrl: String?,
    val audience: ViewCount? = null,
)

data class PublicPlaylistPage(
    val playlist: PublicPlaylist,
    val videos: List<Video>,
    val nextPage: String?,
)

data class SavedPlaylist(
    val id: String,
    val playlist: PublicPlaylist,
)

enum class SearchKind(@StringRes val labelRes: Int, private val filters: Map<ContentSource, String?>) {
    Videos(
        R.string.search_kind_videos,
        mapOf(ContentSource.YouTube to null, ContentSource.BiliBili to null, ContentSource.NicoNico to null),
    ),
    Playlists(R.string.search_kind_playlists, mapOf(ContentSource.YouTube to "|3|playlists")),
    Channels(
        R.string.search_kind_channels,
        mapOf(ContentSource.YouTube to "|2|channels", ContentSource.BiliBili to "|2|channels", ContentSource.Twitch to null),
    ),
    Live(R.string.search_kind_live, mapOf(ContentSource.NicoNico to "|1|lives", ContentSource.Twitch to null)),
    Anime(R.string.search_kind_anime, mapOf(ContentSource.BiliBili to "|3|animes")),
    Movies(R.string.search_kind_movies, mapOf(ContentSource.BiliBili to "|4|movies_and_tv")),
    MusicSongs(R.string.search_kind_music_songs, mapOf(ContentSource.YouTube to "YouTube Music|5|music_songs")),
    MusicVideos(R.string.search_kind_music_videos, mapOf(ContentSource.YouTube to "YouTube Music|6|music_videos")),
    Categories(R.string.search_kind_categories, mapOf(ContentSource.Twitch to null)),
    ;

    // Categories are worth browsing before typing anything: an empty search lists the popular ones.
    val browsable: Boolean get() = this == Categories

    // A plugin searches videos only: its search takes no content filter.
    fun supports(source: VideoService): Boolean = when (source) {
        is ContentSource -> source in filters
        is PluginService -> this == Videos
    }

    fun filterFor(source: VideoService): String? = (source as? ContentSource)?.let(filters::get)

    companion object {
        fun available(source: VideoService): List<SearchKind> = entries.filter { it.supports(source) }
    }
}

data class SearchResults(
    val videos: List<Video> = emptyList(),
    val playlists: List<PublicPlaylist> = emptyList(),
    val channels: List<ChannelSummary> = emptyList(),
    val nextPage: String? = null,
) {
    val size: Int get() = videos.size + playlists.size + channels.size
}

data class ChannelSummary(
    val url: String,
    val name: String,
    val description: String,
    val subscribers: String,
    val avatarUrl: String?,
)
