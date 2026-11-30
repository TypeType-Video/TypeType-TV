package video.typetype.tv.playback

// The connection speed the players measured, or null before they have measured anything.
fun interface MeasuredSpeed {
    fun bitsPerSecond(): Long?

    // With Auto, the quality the measured speed can keep playing; null keeps the device limit alone.
    fun autoHeight(): Int? = AutoQuality.heightFor(bitsPerSecond())
}

object AutoQuality {
    // The speed each size needs to start and keep playing: about one and a half times what YouTube sends for it.
    // Same table as the web player and the Android app.
    private val NEEDED = listOf(
        2160 to 25_000_000L,
        1440 to 13_000_000L,
        1080 to 6_500_000L,
        720 to 3_500_000L,
        480 to 1_800_000L,
    )
    private const val SLOWEST = 360

    fun heightFor(bitsPerSecond: Long?): Int? {
        if (bitsPerSecond == null || bitsPerSecond <= 0L) return null
        return NEEDED.firstOrNull { (_, needed) -> bitsPerSecond >= needed }?.first ?: SLOWEST
    }
}

// DefaultBandwidthMeter announces a starting guess from the network type, with no bytes behind it, whenever the
// network type changes, and keeps announcing that guess until it has seen 2 s or 512 KiB of transfers. Only
// estimates past that point measure this connection.
class MeasuredBandwidth {
    private var elapsedMs = 0L
    private var bytes = 0L
    private var estimate: Long? = null

    @Synchronized
    fun add(sampleElapsedMs: Long, sampleBytes: Long, bitrateEstimate: Long) {
        if (sampleElapsedMs <= 0L && sampleBytes <= 0L) {
            elapsedMs = 0L
            bytes = 0L
            estimate = null
            return
        }
        elapsedMs += sampleElapsedMs.coerceAtLeast(0L)
        bytes += sampleBytes.coerceAtLeast(0L)
        if (elapsedMs >= MEASURED_AFTER_MS || bytes >= MEASURED_AFTER_BYTES) {
            estimate = bitrateEstimate.takeIf { it > 0L }
        }
    }

    @Synchronized
    fun bitsPerSecond(): Long? = estimate

    private companion object {
        const val MEASURED_AFTER_MS = 2_000L
        const val MEASURED_AFTER_BYTES = 512L * 1024L
    }
}
