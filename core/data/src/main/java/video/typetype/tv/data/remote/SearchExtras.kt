package video.typetype.tv.data.remote

import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.Video
import video.typetype.tv.data.VideoService
import video.typetype.tv.data.api.TypeTypeApi

// What the search screen shows around the results: the account's last searches, the words the service suggests for
// a query, and the service's trending videos while nothing is typed.
internal class SearchExtras(
    private val api: TypeTypeApi,
    private val filter: ContentFilter,
    private val branding: DeArrowBranding,
) {
    suspend fun ideas(): List<String> =
        runCatching { api.searchHistory() }.getOrDefault(emptyList())
            .map { it.term.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(IDEA_LIMIT)

    // TypeType-Live serves Twitch apart from the extractor, and the server has no suggestions or trending for it.
    suspend fun suggestions(query: String, source: VideoService): List<String> =
        if (source == ContentSource.Twitch) {
            emptyList()
        } else {
            api.suggestions(query.trim(), source)
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(query.trim(), ignoreCase = true) }
                .distinct()
                .take(SUGGESTION_LIMIT)
        }

    suspend fun trending(source: VideoService): List<Video> =
        if (source == ContentSource.Twitch) {
            emptyList()
        } else {
            branding.apply(filter.allowed(api.trending(source).mapNotNull { it.toVideo() })).take(TRENDING_LIMIT)
        }

    private companion object {
        const val IDEA_LIMIT = 8
        const val SUGGESTION_LIMIT = 8
        const val TRENDING_LIMIT = 12
    }
}
