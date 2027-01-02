package video.typetype.tv.data.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.PluginService
import video.typetype.tv.data.VideoService

class LiveServicesTest {
    private val store = object : DeviceStore {
        val values = mutableMapOf<String, String>()

        override fun flag(key: String, fallback: Boolean) = fallback

        override fun putFlag(key: String, value: Boolean) = Unit

        override fun text(key: String, fallback: String) = values[key] ?: fallback

        override fun putText(key: String, value: String) {
            values[key] = value
        }
    }
    private val twitch = ContentSource.Twitch
    private val kick = PluginService(1000, "Kick")
    private val rumble = PluginService(1001, "Rumble")

    private fun offered(vararg services: VideoService) = LiveServices(store).apply { offer(services.toList()) }

    @Test
    fun everyOfferedServiceIsShownAtFirst() {
        assertEquals(setOf(twitch, kick, rumble), offered(twitch, kick, rumble).current.value)
    }

    @Test
    fun theChoiceIsKeptOnTheTvAndANewPluginIsShown() {
        assertTrue(offered(twitch, kick).toggle(twitch))
        assertEquals(setOf(kick, rumble), offered(twitch, kick, rumble).current.value)
    }

    @Test
    fun theLastServiceStays() {
        val services = offered(twitch, kick)
        assertTrue(services.toggle(twitch))
        assertFalse(services.toggle(kick))
        assertEquals(setOf(kick), services.current.value)
    }

    @Test
    fun aServiceThatIsAwayKeepsItsPlace() {
        offered(twitch, kick, rumble).toggle(kick)
        offered(twitch, rumble).toggle(rumble)
        assertEquals(setOf(twitch), offered(twitch, kick, rumble).current.value)
    }

    @Test
    fun aTabWhoseOnlyServicesWereLeftOutShowsThem() {
        offered(twitch, kick).toggle(kick)
        assertEquals(setOf(kick), offered(kick).current.value)
    }

    @Test
    fun aServiceThatIsNotOfferedCannotBeToggled() {
        assertFalse(offered(kick).toggle(twitch))
    }
}
