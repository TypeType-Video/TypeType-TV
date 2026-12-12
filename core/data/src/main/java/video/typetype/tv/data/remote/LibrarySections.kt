package video.typetype.tv.data.remote

import video.typetype.tv.data.LibrarySection
import video.typetype.tv.data.Video
import video.typetype.tv.data.api.TypeTypeApi

// The sections of the library and the videos of each one.
internal class LibrarySections(
    private val api: TypeTypeApi,
    private val playlists: PublicPlaylistSource,
    private val filter: ContentFilter,
) {
    suspend fun tabs(): List<LibrarySection> {
        val own = runCatching { api.playlists() }.getOrDefault(emptyList())
            .filter { it.videoCount > 0 && !it.name.equals("Watch later", ignoreCase = true) }
            .map { LibrarySection.Playlist(it.id, it.name, it.videoCount) }
        val saved = runCatching { playlists.saved() }.getOrDefault(emptyList())
            .map { LibrarySection.Saved(it.id, it.playlist.url, it.playlist.title, it.playlist.count.toInt()) }
        return listOf(LibrarySection.History, LibrarySection.Favorites, LibrarySection.WatchLater) + own + saved
    }

    suspend fun videos(section: LibrarySection): List<Video> {
        val watched = filter.visibility().watchedThresholdPercent
        val items = when (section) {
            LibrarySection.History -> api.history(HISTORY_LIMIT).map { it.toVideo(resume = true, watched) }
            LibrarySection.Favorites -> api.favorites().map { it.toVideo(resume = false) }
            LibrarySection.WatchLater -> api.watchLater().map { it.toVideo(resume = false) }
            is LibrarySection.Playlist -> api.playlist(section.id).videos.map { it.toVideo(resume = true, watched) }
            is LibrarySection.Saved -> playlists.page(section.url, null).videos
            LibrarySection.Downloads -> emptyList()
        }
        return items.filterNotNull().distinctBy { it.id }.take(LIBRARY_LIMIT)
    }

    private companion object {
        const val HISTORY_LIMIT = 120
        const val LIBRARY_LIMIT = 240
    }
}
