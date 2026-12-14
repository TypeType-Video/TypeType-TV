package video.typetype.tv.data.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.PluginService

class HomeServicesTest {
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

    @Test
    fun everyServiceIsShownAtFirst() {
        assertEquals(ContentSource.extractors.toSet(), HomeServices(store).current.value)
    }

    @Test
    fun aServiceCanBeLeftOutAndTheChoiceIsKeptOnTheTv() {
        val services = HomeServices(store)
        assertTrue(services.toggle(ContentSource.BiliBili))
        assertTrue(services.toggle(ContentSource.NicoNico))
        assertEquals(setOf(ContentSource.YouTube), services.current.value)
        assertEquals(setOf(ContentSource.YouTube), HomeServices(store).current.value)
    }

    @Test
    fun aServiceLeftOutComesBackInTheMix() {
        val services = HomeServices(store)
        services.toggle(ContentSource.BiliBili)
        services.toggle(ContentSource.BiliBili)
        assertEquals(ContentSource.extractors.toSet(), services.current.value)
    }

    @Test
    fun theLastServiceStays() {
        val services = HomeServices(store)
        services.toggle(ContentSource.YouTube)
        services.toggle(ContentSource.BiliBili)
        assertFalse(services.toggle(ContentSource.NicoNico))
        assertEquals(setOf(ContentSource.NicoNico), services.current.value)
    }

    @Test
    fun twitchIsNotAHomeService() {
        val services = HomeServices(store)
        assertFalse(services.toggle(ContentSource.Twitch))
        assertEquals(ContentSource.extractors.toSet(), services.current.value)
    }

    @Test
    fun anUnknownSavedValueFallsBackToEveryService() {
        store.putText("home-services", "Vimeo")
        assertEquals(ContentSource.extractors.toSet(), HomeServices(store).current.value)
    }

    @Test
    fun offeredPluginsDefaultToShownEvenWhenBuiltInsWereFiltered() {
        val kick = PluginService(1000, "Kick", listOf("kick.com"))
        val rumble = PluginService(1001, "Rumble", listOf("rumble.com"))
        val services = HomeServices(store)
        services.toggle(ContentSource.BiliBili)
        services.toggle(ContentSource.NicoNico)

        services.offer(listOf(kick, rumble))
        assertEquals(ContentSource.extractors + listOf(kick, rumble), services.available.value)
        assertEquals(setOf(ContentSource.YouTube, kick, rumble), services.current.value)
    }

    @Test
    fun aPluginCanBeHiddenAndKeptHiddenAcrossSessions() {
        val kick = PluginService(1000, "Kick", listOf("kick.com"))
        val rumble = PluginService(1001, "Rumble", listOf("rumble.com"))
        val services = HomeServices(store)
        services.offer(listOf(kick, rumble))
        assertTrue(services.toggle(kick))
        assertEquals(ContentSource.extractors.toSet() + rumble, services.current.value)

        val restored = HomeServices(store)
        restored.offer(listOf(kick, rumble))
        assertEquals(ContentSource.extractors.toSet() + rumble, restored.current.value)
    }

    @Test
    fun togglingOtherServicesKeepsAnUnavailablePluginHidden() {
        val kick = PluginService(1000, "Kick")
        val rumble = PluginService(1001, "Rumble")
        val services = HomeServices(store)
        services.offer(listOf(kick, rumble))
        assertTrue(services.toggle(kick))
        services.offer(listOf(rumble))

        assertTrue(services.toggle(ContentSource.BiliBili))
        assertTrue(services.toggle(rumble))
        services.offer(listOf(kick, rumble))

        assertEquals(setOf(ContentSource.YouTube, ContentSource.NicoNico), services.current.value)
    }

    @Test
    fun aPluginCanBeTheOnlyShownService() {
        val kick = PluginService(1000, "Kick", listOf("kick.com"))
        val services = HomeServices(store)
        services.offer(listOf(kick))
        ContentSource.extractors.forEach { assertTrue(services.toggle(it)) }
        assertEquals(setOf(kick), services.current.value)
        assertFalse(services.toggle(kick))

        val restored = HomeServices(store)
        restored.offer(listOf(kick))
        assertEquals(setOf(kick), restored.current.value)
    }
}
