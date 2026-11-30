package video.typetype.tv.data.remote

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FormattersTest {
    private val original = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(original)

    @Test
    fun aRoundCountDropsItsDecimal() {
        Locale.setDefault(Locale.US)
        assertEquals("55K", Formatters.compactCount(55_000))
        assertEquals("1.3M", Formatters.compactCount(1_250_000))
        assertEquals("940", Formatters.compactCount(940))
    }

    @Test
    fun aRoundCountDropsItsDecimalWithADecimalComma() {
        Locale.setDefault(Locale.FRANCE)
        assertEquals("55K", Formatters.compactCount(55_000))
        assertEquals("1,3M", Formatters.compactCount(1_250_000))
    }
}
