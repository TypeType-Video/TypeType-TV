package video.typetype.tv.data.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.SettingItem
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.data.remote.TextProvider

class InterfaceSettingsTest {
    private class MemoryStore : DeviceStore {
        val values = mutableMapOf<String, Any>()

        override fun flag(key: String, fallback: Boolean) = values[key] as? Boolean ?: fallback

        override fun putFlag(key: String, value: Boolean) {
            values[key] = value
        }

        override fun text(key: String, fallback: String) = values[key] as? String ?: fallback

        override fun putText(key: String, value: String) {
            values[key] = value
        }
    }

    private val texts = object : TextProvider {
        override fun text(id: Int) = "text-$id"
    }
    private val store = MemoryStore()
    private val settings = InterfaceSettings(store)

    @Test
    fun theTypeTypeKeyboardIsUsedUntilTheBoxChoosesTheSystemOne() {
        assertEquals(SearchKeyboardChoice.TypeType, settings.searchKeyboard.value)
        assertTrue(settings.update("search-keyboard", "system"))
        assertEquals(SearchKeyboardChoice.System, settings.searchKeyboard.value)
        assertEquals(SearchKeyboardChoice.System, InterfaceSettings(store).searchKeyboard.value)
    }

    @Test
    fun unknownValuesAndSettingsAreRefused() {
        assertFalse(settings.update("search-keyboard", "dvorak"))
        assertFalse(settings.update("intro", "off"))
        assertEquals(SearchKeyboardChoice.TypeType, settings.searchKeyboard.value)
    }

    @Test
    fun theGroupSitsBeforePerformance() {
        val groups = settings.addTo(listOf(SettingsGroup("performance", 0, emptyList())), texts)
        assertEquals(listOf("interface", "performance"), groups.map { it.id })
        val choice = groups.first().items.single() as SettingItem.Choice
        assertEquals(listOf("typetype", "system"), choice.wireValues)
    }
}
