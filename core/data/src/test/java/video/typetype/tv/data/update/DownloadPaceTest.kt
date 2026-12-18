package video.typetype.tv.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadPaceTest {
    private var now = 1_000L
    private val pace = DownloadPace { now }

    private fun after(millis: Long, bytes: Long): DownloadProgress? {
        now += millis
        return pace.next(bytes, TOTAL)
    }

    @Test
    fun theSpeedComesAfterHalfASecondAndGivesTheTimeLeft() {
        assertNull(after(0, 0)?.bytesPerSecond)
        val progress = after(500, 1_000_000)
        assertEquals(2_000_000L, progress?.bytesPerSecond)
        assertEquals(4L, progress?.secondsLeft)
        assertEquals(0.1f, progress?.fraction)
    }

    @Test
    fun aSuddenChangeOfSpeedIsSmoothed() {
        after(0, 0)
        after(500, 1_000_000)
        assertEquals(1_400_000L, after(500, 1_000_000)?.bytesPerSecond)
    }

    @Test
    fun updatesAreSpacedOutButTheEndIsAlwaysShown() {
        assertNotNull(after(0, 0))
        assertNull(after(50, 100))
        assertNotNull(after(250, 200))
        assertNotNull(after(1, TOTAL))
    }

    private companion object {
        const val TOTAL = 10_000_000L
    }
}
