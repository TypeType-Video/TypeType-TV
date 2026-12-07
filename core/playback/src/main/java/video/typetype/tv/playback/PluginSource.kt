package video.typetype.tv.playback

import video.typetype.tv.data.dto.StreamDto

sealed interface PluginSource {
    val path: String

    data class Playlist(override val path: String) : PluginSource

    data class File(override val path: String, val height: Int) : PluginSource

    companion object {
        private const val DEFAULT_MAX_HEIGHT = 1080

        // Many plugin sites, PeerTube copies federated from another instance among them, give one MP4 per height and
        // no playlist: play the tallest file within the cap as it is, or the smallest one when all are taller.
        fun pick(stream: StreamDto, maxHeight: Int?): PluginSource? {
            if (stream.hlsUrl.isNotBlank()) return Playlist(stream.hlsUrl)
            val files = stream.videoStreams
                .filter { it.url.startsWith("/plugins/media/") && it.mimeType.contains("video/mp4") }
                .sortedByDescending { it.height }
            val cap = maxHeight ?: DEFAULT_MAX_HEIGHT
            val best = files.firstOrNull { it.height <= cap } ?: files.lastOrNull() ?: return null
            return File(best.url, best.height)
        }
    }
}
