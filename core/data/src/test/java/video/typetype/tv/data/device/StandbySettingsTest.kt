package video.typetype.tv.data.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.SettingItem
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.data.remote.TextProvider
import video.typetype.tv.resources.R

class StandbySettingsTest {
    private class MemoryStore : DeviceStore {
        private val values = mutableMapOf<String, String>()
        override fun flag(key: String, fallback: Boolean) = values[key]?.toBoolean() ?: fallback
        override fun putFlag(key: String, value: Boolean) = values.set(key, value.toString())
        override fun text(key: String, fallback: String) = values[key] ?: fallback
        override fun putText(key: String, value: String) = values.set(key, value)
    }

    private val texts = object : TextProvider {
        override fun text(id: Int): String = ""
    }
    private var allowed = false
    private val settings = StandbySettings(MemoryStore()) { allowed }

    private fun toggle(): SettingItem.Toggle {
        val name = SettingItem.Text("remote-name", R.string.settings_remote_name, "Salon", 40)
        val group = settings.addTo(listOf(SettingsGroup("remote", R.string.settings_group_remote, listOf(name))), texts).single()
        return group.items[1] as SettingItem.Toggle
    }

    @Test
    fun androidIsAskedFirstAndTheSettingFollowsItsAnswer() {
        assertFalse(toggle().defaultValue)
        assertNotNull(toggle().permissionRes)
        assertTrue(settings.update(StandbySettings.ID, "true"))
        assertFalse(settings.current.value)
        allowed = true
        assertTrue(toggle().defaultValue)
        assertNull(toggle().permissionRes)
        assertTrue(settings.current.value)
        allowed = false
        settings.refresh()
        assertFalse(settings.current.value)
    }

    @Test
    fun itStaysOffUntilSomeoneTurnsItOn() {
        allowed = true
        assertFalse(toggle().defaultValue)
        assertEquals(false, settings.update("remote-name", "Chambre"))
    }
}
