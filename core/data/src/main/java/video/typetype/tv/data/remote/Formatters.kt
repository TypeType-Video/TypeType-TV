package video.typetype.tv.data.remote

import video.typetype.tv.data.WatchedRule
import kotlin.math.roundToLong

object Formatters {
    fun compactCount(count: Long): String {
        if (count < 0) return ""
        return when {
            count < 1_000L -> count.toString()
            count < 1_000_000L -> scaled(count, 1_000.0, "K")
            count < 1_000_000_000L -> scaled(count, 1_000_000.0, "M")
            else -> scaled(count, 1_000_000_000.0, "B")
        }
    }

    fun resumeFraction(progressSeconds: Long, durationSeconds: Long, watchedThresholdPercent: Int = 0): Float? {
        if (durationSeconds <= 0L || progressSeconds <= 0L) return null
        if (WatchedRule.isWatched(progressSeconds * 1_000L, durationSeconds, watchedThresholdPercent)) return null
        return (progressSeconds.toFloat() / durationSeconds.toFloat()).takeIf { it >= MIN_RESUME }
    }

    private fun scaled(count: Long, divisor: Double, suffix: String): String {
        val value = count / divisor
        val whole = value >= 100.0 || (value * 10.0).roundToLong() % 10L == 0L
        return (if (whole) "%.0f" else "%.1f").format(value) + suffix
    }

    private const val MIN_RESUME = 0.02f
}
