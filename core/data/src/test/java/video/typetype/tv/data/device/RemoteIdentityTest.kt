package video.typetype.tv.data.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.SettingItem
import video.typetype.tv.data.remote.TextProvider
import video.typetype.tv.resources.R

class RemoteIdentityTest {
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

    private val store = MemoryStore()
    private val texts = object : TextProvider {
        override fun text(id: Int) = ""
    }

    @Test
    fun theIdIsMadeOnceAndKept() {
        val first = RemoteIdentity(store) { "Shield" }
        assertTrue(first.deviceId, Regex("^tv-[A-Za-z0-9-]{36}$").matches(first.deviceId))
        assertEquals(first.deviceId, RemoteIdentity(store) { "Shield" }.deviceId)
    }

    @Test
    fun theNameStartsAsTheBoxNameAndARenameIsKept() {
        val identity = RemoteIdentity(store) { "Living room Shield" }
        assertEquals("Living room Shield", identity.name.value)
        identity.rename("  Chambre   d'amis ")
        assertEquals("Chambre d'amis", identity.name.value)
        assertEquals("Chambre d'amis", RemoteIdentity(store) { "Living room Shield" }.name.value)
    }

    @Test
    fun aBlankRenameIsIgnoredAndALongOneIsCut() {
        val identity = RemoteIdentity(store) { "Shield" }
        identity.rename("   ")
        assertEquals("Shield", identity.name.value)
        identity.rename("x".repeat(60))
        assertEquals(40, identity.name.value.length)
    }

    @Test
    fun theNameIsASettingTheTvCanChange() {
        val identity = RemoteIdentity(store) { "Shield" }
        val item = identity.addTo(emptyList(), texts).single().items.first()
        assertEquals(SettingItem.Text("remote-name", R.string.settings_remote_name, "Shield", 40), item)
        assertTrue(identity.update("remote-name", " Salon "))
        assertEquals("Salon", identity.name.value)
        assertFalse(identity.update("screensaver-after", "5"))
    }
}
