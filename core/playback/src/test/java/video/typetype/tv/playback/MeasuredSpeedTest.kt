package video.typetype.tv.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeasuredSpeedTest {
    @Test
    fun `the starting guess does not count`() {
        val measured = MeasuredBandwidth()
        measured.add(sampleElapsedMs = 0, sampleBytes = 0, bitrateEstimate = 2_400_000)
        measured.add(sampleElapsedMs = 300, sampleBytes = 100_000, bitrateEstimate = 610_000)

        assertNull(measured.bitsPerSecond())
    }

    @Test
    fun `an estimate counts after two seconds or 512 KiB of transfers`() {
        val slow = MeasuredBandwidth()
        slow.add(sampleElapsedMs = 1_200, sampleBytes = 200_000, bitrateEstimate = 610_000)
        slow.add(sampleElapsedMs = 900, sampleBytes = 200_000, bitrateEstimate = 4_000_000)
        val fast = MeasuredBandwidth()
        fast.add(sampleElapsedMs = 50, sampleBytes = 600_000, bitrateEstimate = 90_000_000)

        assertEquals(4_000_000L, slow.bitsPerSecond())
        assertEquals(90_000_000L, fast.bitsPerSecond())
    }

    @Test
    fun `a network change starts over`() {
        val measured = MeasuredBandwidth()
        measured.add(sampleElapsedMs = 50, sampleBytes = 600_000, bitrateEstimate = 90_000_000)
        measured.add(sampleElapsedMs = 0, sampleBytes = 0, bitrateEstimate = 2_400_000)

        assertNull(measured.bitsPerSecond())
    }

    @Test
    fun `auto follows the measured speed`() {
        assertNull(AutoQuality.heightFor(null))
        assertEquals(2160, AutoQuality.heightFor(40_000_000))
        assertEquals(1080, AutoQuality.heightFor(8_000_000))
        assertEquals(720, AutoQuality.heightFor(5_000_000))
        assertEquals(360, AutoQuality.heightFor(900_000))
    }
}
