package video.typetype.tv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import video.typetype.tv.ui.components.KeyboardLayout
import video.typetype.tv.ui.components.SearchInput

class SearchInputTest {
    @Test
    fun `characters are appended in order`() {
        var query = ""
        "tv".forEach { query = SearchInput.append(query, it) }
        assertEquals("tv", query)
    }

    @Test
    fun `leading and repeated spaces are ignored`() {
        assertEquals("", SearchInput.append("", ' '))
        assertEquals("night ", SearchInput.append("night", ' '))
        assertEquals("night ", SearchInput.append("night ", ' '))
    }

    @Test
    fun `query length is capped`() {
        val full = "a".repeat(SearchInput.MAX_LENGTH)
        assertEquals(full, SearchInput.append(full, 'b'))
    }

    @Test
    fun `delete removes the last character and tolerates empty input`() {
        assertEquals("ni", SearchInput.delete("nig"))
        assertEquals("", SearchInput.delete(""))
    }

    @Test
    fun `every keyboard layout has each letter and digit once`() {
        KeyboardLayout.entries.forEach { layout ->
            val keys = layout.rows.joinToString("")
            assertEquals(layout.name, 36, keys.length)
            assertTrue(layout.name, (('a'..'z') + ('0'..'9')).all { it in keys })
            assertTrue(layout.name, layout.rows.all { it.length <= KeyboardLayout.WIDEST_ROW })
        }
    }

    @Test
    fun `the keyboard follows the system language`() {
        assertEquals(KeyboardLayout.Azerty, KeyboardLayout.forLocale(Locale.FRANCE))
        assertEquals(KeyboardLayout.Azerty, KeyboardLayout.forLocale(Locale.forLanguageTag("nl-BE")))
        assertEquals(KeyboardLayout.Qwerty, KeyboardLayout.forLocale(Locale.CANADA_FRENCH))
        assertEquals(KeyboardLayout.Qwertz, KeyboardLayout.forLocale(Locale.GERMANY))
        assertEquals(KeyboardLayout.Qwertz, KeyboardLayout.forLocale(Locale.forLanguageTag("fr-CH")))
        assertEquals(KeyboardLayout.Qwerty, KeyboardLayout.forLocale(Locale.US))
        assertEquals(KeyboardLayout.Qwerty, KeyboardLayout.forLocale(Locale.JAPAN))
    }

    @Test
    fun typedKeysKeepLettersDigitsAndSpaces() {
        assertEquals('a', SearchInput.typed('A'.code))
        assertEquals('7', SearchInput.typed('7'.code))
        assertEquals(' ', SearchInput.typed(' '.code))
        assertEquals('é', SearchInput.typed('É'.code))
        assertEquals(null, SearchInput.typed(0))
        assertEquals(null, SearchInput.typed('\n'.code))
        assertEquals(null, SearchInput.typed('#'.code))
    }
}
