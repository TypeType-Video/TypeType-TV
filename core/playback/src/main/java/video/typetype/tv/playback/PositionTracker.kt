package video.typetype.tv.playback

import android.os.Handler
import android.os.Looper
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import java.util.concurrent.atomic.AtomicLong

// Positions are in the time of the media: a live counts from its own start, while its player position counts from the
// oldest point the viewer can go back to.
class PositionTracker(private val player: Player, startMs: Long, private val live: Boolean = false) {
    private val window = Timeline.Window()
    private val position = AtomicLong(startMs)
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            update(player.currentPosition)
            handler.postDelayed(this, REFRESH_MILLIS)
        }
    }
    private val discontinuities = object : Player.Listener {
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            update(newPosition.positionMs)
        }
    }

    fun start() {
        player.addListener(discontinuities)
        handler.post(refresh)
    }

    fun stop() {
        handler.removeCallbacks(refresh)
        player.removeListener(discontinuities)
    }

    fun currentMs(): Long = position.get()

    private fun update(positionMs: Long) {
        if (!live) {
            position.set(positionMs)
            return
        }
        val timeline = player.currentTimeline
        if (timeline.isEmpty) return
        timeline.getWindow(player.currentMediaItemIndex, window)
        if (!window.isPlaceholder) position.set(positionMs + window.positionInFirstPeriodMs)
    }

    private companion object {
        const val REFRESH_MILLIS = 200L
    }
}
