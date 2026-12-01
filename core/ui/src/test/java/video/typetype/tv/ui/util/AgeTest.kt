package video.typetype.tv.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AgeTest {
    private val now = 1_800_000_000_000L

    @Test
    fun anUnknownOrFutureDateHasNoAge() {
        assertNull(Age.of(now, 0L))
        assertNull(Age.of(now, now + 60_000L))
    }

    @Test
    fun theAgeTakesTheLargestWholeUnit() {
        assertEquals(Age(Age.Unit.Now, 0), Age.of(now, now - 30_000L))
        assertEquals(Age(Age.Unit.Minute, 5), Age.of(now, now - 5 * MINUTE))
        assertEquals(Age(Age.Unit.Hour, 3), Age.of(now, now - 3 * HOUR))
        assertEquals(Age(Age.Unit.Day, 3), Age.of(now, now - 3 * DAY))
        assertEquals(Age(Age.Unit.Week, 2), Age.of(now, now - 15 * DAY))
        assertEquals(Age(Age.Unit.Month, 2), Age.of(now, now - 65 * DAY))
        assertEquals(Age(Age.Unit.Year, 7), Age.of(now, now - 7 * 366 * DAY))
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
    }
}
