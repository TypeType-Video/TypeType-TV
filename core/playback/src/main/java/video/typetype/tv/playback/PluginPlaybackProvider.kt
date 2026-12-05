package video.typetype.tv.playback

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import video.typetype.tv.data.InstanceUrls
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.data.net.FailureCategory
import video.typetype.tv.data.session.Backend
import video.typetype.tv.data.session.StreamAccess

// Plugin videos come as one HLS playlist whose links the server signed for that plugin, so the player only follows
// them; the variant is left to the player unless the viewer picked a quality.
@UnstableApi
class PluginPlaybackProvider(
    private val backend: Backend,
    private val access: StreamAccess,
    private val online: () -> Boolean = { true },
) {
    suspend fun open(context: Context, videoUrl: String, request: PlaybackRequest): PlayerHandle {
        val stream = request.stream ?: access.anonymousFirst { backend.api.streamFor(videoUrl, it) }
        val address = InstanceUrls.resolve(backend.apiBase, stream.hlsUrl)
            ?: throw ApiException(ApiFailure(FailureCategory.Contract, null, "playback_unavailable", "No compatible video format", null))
        val player = TvPlayers.create(context, request.preview)
        val source = HlsMediaSource.Factory(OkHttpDataSource.Factory(backend.mediaHttp))
            .setLoadErrorHandlingPolicy(MediaLoadErrorPolicy(online))
            .createMediaSource(MediaItem.fromUri(address))
        player.setMediaSource(source, request.startMs)
        val handle = PlayerHandle(player = player)
        request.maxHeight?.let(handle::capVideoHeight)
        player.prepare()
        player.playWhenReady = true
        request.trace?.let {
            player.addListener(FirstFrameTrace(it))
            player.addAnalyticsListener(StartupLoads(it))
        }
        return handle
    }
}
