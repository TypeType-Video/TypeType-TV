package video.typetype.tv.playback

import android.content.Context
import androidx.media3.common.util.UnstableApi
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.TwitchUrls
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.data.net.FailureCategory
import video.typetype.tv.data.net.refusedByYoutube
import video.typetype.tv.data.session.Backend
import video.typetype.tv.data.session.StreamAccess
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

@UnstableApi
class RoutingPlaybackProvider(
    backend: Backend,
    codecs: CodecSupport,
    access: StreamAccess,
    private val failures: DecoderFailures? = null,
    preference: CodecPreference = CodecPreference { null },
    online: () -> Boolean = { true },
    speed: MeasuredSpeed = MeasuredSpeed { null },
    screen: ScreenHeight = ScreenHeight { null },
) : PlaybackProvider {
    private val youtube = SabrPlaybackProvider(backend, codecs, access, online, preference, speed, screen)
    private val standard = StandardPlaybackProvider(backend, codecs, access, online, preference, speed, screen)
    private val live = HlsPlayerFactory(backend, online)
    private val liveSabr = LiveSabr(codecs, speed, screen = screen)
    private val twitch = TwitchPlaybackProvider(backend, online)
    private val plugin = PluginPlaybackProvider(backend, access, online)

    override fun preload(videoUrl: String, request: PlaybackRequest) {
        if (request.liveManifest == null && ContentSource.of(videoUrl) == ContentSource.YouTube) youtube.preload(videoUrl, request)
    }

    override fun decoderFailed(mimeType: String): Boolean = failures?.record(mimeType) ?: false

    override fun liveSabrFailed(videoUrl: String) = liveSabr.refuse(videoUrl)

    private suspend fun openLiveSabr(context: Context, videoUrl: String, request: PlaybackRequest): PlayerHandle? {
        if (request.preview || !liveSabr.suits(videoUrl, request.stream, request.maxHeight)) return null
        val opened = try {
            withTimeoutOrNull(LIVE_SABR_TIMEOUT_MILLIS) { youtube.open(context, videoUrl, request) }
        } catch (failure: IOException) {
            if ((failure as? ApiException)?.failure?.refusedByYoutube == true) throw failure
            null
        }
        if (opened == null) liveSabr.refuse(videoUrl)
        return opened
    }

    override suspend fun open(context: Context, videoUrl: String, request: PlaybackRequest): PlayerHandle {
        request.liveManifest?.let {
            return openLiveSabr(context, videoUrl, request) ?: live.open(context, it, request.maxHeight)
        }
        TwitchUrls.parse(videoUrl)?.let { return twitch.open(context, it, request) }
        return when (ContentSource.of(videoUrl)) {
            ContentSource.YouTube -> youtube.open(context, videoUrl, request)
            ContentSource.BiliBili, ContentSource.NicoNico -> standard.open(context, videoUrl, request)
            null -> plugin.open(context, videoUrl, request)
            ContentSource.Twitch -> throw ApiException(
                ApiFailure(FailureCategory.Contract, null, "unsupported_source", "This video source is not supported", null),
            )
        }
    }

    private companion object {
        const val LIVE_SABR_TIMEOUT_MILLIS = 12_000L
    }
}
