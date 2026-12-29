package video.typetype.tv.data.remote

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.dto.ServiceDto
import video.typetype.tv.data.PluginService
import video.typetype.tv.data.SettingActions
import video.typetype.tv.data.SettingItem

class ContentSettingsTest {
    private val texts = object : TextProvider {
        override fun text(id: Int): String = "text $id"
    }

    @Test
    fun aHiddenRowShowsAsASwitchThatIsOff() {
        val settings = buildJsonObject {
            put("hideShorts", true)
            put("hideComments", false)
        }
        val items = ContentSettings.group(settings, texts).items.filterIsInstance<SettingItem.Toggle>().associateBy { it.id }
        assertFalse(items.getValue("show-shorts").defaultValue)
        assertTrue(items.getValue("show-comments").defaultValue)
        assertTrue(items.getValue("show-related").defaultValue)
    }

    @Test
    fun turningAShowSwitchOffWritesTheHideFlag() {
        val patch = buildJsonObject { assertTrue(ContentSettings.write(this, "show-shorts", "false")) }
        assertEquals(JsonPrimitive(true), patch["hideShorts"])
    }

    @Test
    fun musicOnHomeShowsOnlyWhenTheServerKnowsIt() {
        fun ids(settings: JsonObject) = ContentSettings.group(settings, texts).items.map { it.id }
        assertFalse("show-music" in ids(buildJsonObject { put("hideShorts", false) }))
        assertTrue("show-music" in ids(buildJsonObject { put("hideMusicOnHome", false) }))
        val patch = buildJsonObject { assertTrue(ContentSettings.write(this, "show-music", "false")) }
        assertEquals(JsonPrimitive(true), patch["hideMusicOnHome"])
    }

    @Test
    fun onlyTheSwitchesThatShapeTheHomeReloadIt() {
        val shown = ContentSettings.group(buildJsonObject { put("hideMusicOnHome", false) }, texts).items.map { it.id }
        val home = listOf("show-continue", "show-recommendations", "show-music", "show-shorts")
        assertEquals(home, shown.filter(SettingActions::changesHome))
    }

    @Test
    fun theStartPageAndSearchServiceUseTheServerNames() {
        val settings = buildJsonObject {
            put("defaultLandingPage", "watch-later")
            put("defaultService", 6)
        }
        val choices = ContentSettings.group(settings, texts).items.filterIsInstance<SettingItem.Choice>().associateBy { it.id }
        val landing = choices.getValue("landing")
        val service = choices.getValue("service")
        assertEquals("watch-later", landing.wireValues[landing.defaultIndex])
        assertEquals("6", service.wireValues[service.defaultIndex])
        val patch = buildJsonObject {
            assertTrue(ContentSettings.write(this, "service", "5"))
            assertTrue(ContentSettings.write(this, "landing", "history"))
        }
        assertEquals(JsonPrimitive(5), patch["defaultService"])
        assertEquals(JsonPrimitive("history"), patch["defaultLandingPage"])
    }

    @Test
    fun otherSettingsAreLeftToTheCaller() {
        buildJsonObject { assertFalse(ContentSettings.write(this, "quality", "720p")) }
    }

    @Test
    fun aPluginServiceCanBeTheSearchDefault() {
        val settings = buildJsonObject { put("defaultService", 1001) }
        val plugins = listOf(PluginService(1001, "PeerTube"))
        val service = ContentSettings.group(settings, texts, plugins).items.filterIsInstance<SettingItem.Choice>().single { it.id == "service" }
        assertEquals("PeerTube", service.options[service.defaultIndex])
        assertEquals("1001", service.wireValues[service.defaultIndex])
    }

    @Test
    fun onlyAvailablePluginServicesThatSearchAreOffered() {
        val services = listOf(
            ServiceDto(0, "YouTube", "builtin", listOf("search"), true),
            ServiceDto(1000, "Paused", "plugin", listOf("search"), false),
            ServiceDto(1001, "PeerTube", "plugin", listOf("search", "video"), true),
            ServiceDto(1002, "Links", "plugin", listOf("video"), true),
        )
        assertEquals(listOf(PluginService(1001, "PeerTube")), services.searchablePlugins())
    }

    @Test
    fun onlyAvailablePluginServicesThatTrendAreOfferedOnHome() {
        val services = listOf(
            ServiceDto(0, "YouTube", "builtin", listOf("trending"), true),
            ServiceDto(1000, "Paused", "plugin", listOf("trending"), false),
            ServiceDto(1001, "Kick", "plugin", listOf("search", "trending"), true, listOf("kick.com"), "/plugins/icons/1001"),
            ServiceDto(1002, "SearchOnly", "plugin", listOf("search"), true),
        )
        assertEquals(listOf(PluginService(1001, "Kick", listOf("kick.com"), "/plugins/icons/1001")), services.homePlugins())
    }
}
