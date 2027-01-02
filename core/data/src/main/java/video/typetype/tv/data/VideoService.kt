package video.typetype.tv.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

// A service the viewer can search or browse on the home: one built into TypeType, or one a plugin added on this server.
sealed interface VideoService {
    val serviceId: Int
}

data class PluginService(
    override val serviceId: Int,
    val name: String,
    val urlHosts: List<String> = emptyList(),
    val iconUrl: String? = null,
) : VideoService {
    val trendingShelfId: String get() = "trending-plugin-$serviceId"
    val liveShelfId: String get() = "$LIVE_SHELF_PREFIX$serviceId"

    fun owns(videoUrl: String): Boolean {
        if (urlHosts.isEmpty()) return false
        val host = videoUrl.toHttpUrlOrNull()?.host?.lowercase() ?: return false
        return urlHosts.any { candidate ->
            val normalized = candidate.lowercase()
            host == normalized || host.endsWith(".$normalized")
        }
    }

    companion object {
        // The server numbers plugin services from here, after every service it knows.
        const val FIRST_ID = 1000

        const val LIVE_SHELF_PREFIX = "live-plugin-"
    }
}

fun VideoService.owns(videoUrl: String): Boolean = when (this) {
    is ContentSource -> ContentSource.of(videoUrl) == this
    is PluginService -> owns(videoUrl)
}
