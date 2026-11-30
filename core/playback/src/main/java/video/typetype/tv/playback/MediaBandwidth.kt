package video.typetype.tv.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.upstream.BandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter

// Every player built by TvPlayers reports its media transfers, SABR included, to this process-wide meter.
@OptIn(UnstableApi::class)
class MediaBandwidth(context: Context) : MeasuredSpeed {
    private val measured = MeasuredBandwidth()
    private val listener = BandwidthMeter.EventListener { elapsedMs, bytes, bitrateEstimate ->
        measured.add(elapsedMs.toLong(), bytes, bitrateEstimate)
    }

    init {
        DefaultBandwidthMeter.getSingletonInstance(context)
            .addEventListener(Handler(Looper.getMainLooper()), listener)
    }

    override fun bitsPerSecond(): Long? = measured.bitsPerSecond()
}
