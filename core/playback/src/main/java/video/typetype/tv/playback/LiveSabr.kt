package video.typetype.tv.playback

import android.os.SystemClock
import video.typetype.tv.data.VideoIds
import video.typetype.tv.data.dto.StreamDto
import java.util.concurrent.ConcurrentHashMap

// A YouTube live goes over SABR only for the qualities its HLS playlist lacks, and back to HLS for a while once SABR
// failed on it.
class LiveSabr(
    private val codecs: CodecSupport,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    private val refusedAt = ConcurrentHashMap<String, Long>()

    fun suits(videoUrl: String, stream: StreamDto?): Boolean {
        if (stream == null || !stream.isLive || !FormatSelector.hasSabrFormats(stream)) return false
        val refused = refusedAt[key(videoUrl)]
        if (refused != null && clock() - refused < REFUSAL_MILLIS) return false
        return FormatSelector.heights(stream, Int.MAX_VALUE, codecs).any { it > HLS_LIVE_HEIGHT }
    }

    fun refuse(videoUrl: String) {
        refusedAt[key(videoUrl)] = clock()
    }

    private fun key(videoUrl: String) = VideoIds.parse(videoUrl) ?: videoUrl

    private companion object {
        const val HLS_LIVE_HEIGHT = 1080
        const val REFUSAL_MILLIS = 5 * 60_000L
    }
}
