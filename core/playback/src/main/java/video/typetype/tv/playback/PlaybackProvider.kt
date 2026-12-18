package video.typetype.tv.playback

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import video.typetype.tv.data.SubtitleTrack
import video.typetype.tv.data.dto.StreamDto

data class PlaybackRequest(
    val startMs: Long = 0L,
    val maxHeight: Int? = null,
    val subtitles: List<SubtitleTrack> = emptyList(),
    val liveManifest: String? = null,
    val audioTrackId: String? = null,
    val audioLanguage: String = "",
    val preferOriginalAudio: Boolean = false,
    val stream: StreamDto? = null,
    val trace: StartupTrace? = null,
    val preview: Boolean = false,
)

@androidx.annotation.OptIn(UnstableApi::class)
class PlayerHandle(
    val player: ExoPlayer,
    val heights: List<Int> = emptyList(),
    val captionLanguages: List<CaptionLanguage> = emptyList(),
    val isLive: Boolean = false,
    val isRecording: Boolean = false,
    // An HLS live switches quality by itself; a live over SABR plays one quality and is opened again for another.
    val adaptsInPlace: Boolean = isLive,
    val audioTracks: List<AudioTrackChoice> = emptyList(),
    val audioTrackId: String? = null,
    // True while the server is changing the connection YouTube refuses: the buffer plays on, then the picture waits.
    val youtubeRepair: StateFlow<Boolean> = MutableStateFlow(false),
    private val onRelease: () -> Unit = {},
) {
    // The decoder starts once media arrives, after the handle exists; the statistics can be opened at any time.
    @Volatile
    var videoDecoder: String? = null
        private set

    init {
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                videoDecoder = decoderName
            }
        })
    }

    fun selectCaption(language: String?) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, language == null)
            .apply { if (language != null) setPreferredTextLanguage(language) }
            .build()
    }

    // A live stream is adaptive HLS: its quality is capped in place instead of reopening the stream.
    fun capVideoHeight(height: Int?) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(Int.MAX_VALUE, height ?: Int.MAX_VALUE)
            .setMinVideoSize(0, height ?: 0)
            .build()
    }

    fun release() {
        onRelease()
        player.release()
    }
}

data class CaptionLanguage(val tag: String, val label: String)

interface PlaybackProvider {
    suspend fun open(context: Context, videoUrl: String, request: PlaybackRequest): PlayerHandle

    // Prepares what open() will need for this request, in the background; providers with nothing to prepare ignore it.
    fun preload(videoUrl: String, request: PlaybackRequest) = Unit

    // A decoder of this codec failed while playing. Returns true when the next open will use another codec.
    fun decoderFailed(mimeType: String): Boolean = false

    // A live stopped playing over SABR: the next open uses its HLS playlist.
    fun liveSabrFailed(videoUrl: String) = Unit
}
