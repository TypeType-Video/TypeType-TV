package video.typetype.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.data.AccountBadge
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.LiveContent
import video.typetype.tv.data.MockCatalog
import video.typetype.tv.data.MockContentRepository
import video.typetype.tv.data.PluginService
import video.typetype.tv.data.Shelf
import video.typetype.tv.data.VideoService
import video.typetype.tv.data.device.LiveServices
import video.typetype.tv.data.device.MemoryDeviceStore
import video.typetype.tv.navigation.TopTab
import video.typetype.tv.ui.components.TopNav
import video.typetype.tv.ui.live.LiveScreen
import video.typetype.tv.ui.live.LiveSession

@OptIn(ExperimentalTestApi::class)
class LiveServicesMenuTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val kick = PluginService(1000, "Kick")
    private val rumble = PluginService(1001, "Rumble")
    private val quiet = (1..5).map { PluginService(1001 + it, "Quiet $it") }
    private val session = LiveSession()
    private val services = LiveServices(MemoryDeviceStore())
    private val repository = object : ContentRepository by MockContentRepository(0) {
        override suspend fun liveTab() = LiveContent(listOf(Shelf("twitch-popular", "Live on Twitch", MockCatalog.all.take(5))))

        override suspend fun liveShelf(id: String): Shelf? = when (id) {
            kick.liveShelfId -> Shelf(id, "Live on Kick", MockCatalog.all.drop(5).take(5))
            rumble.liveShelfId -> Shelf(id, "Live on Rumble", MockCatalog.all.drop(2).take(5))
            else -> null
        }
    }

    private fun show(vararg offered: VideoService) {
        services.offer(offered.toList())
        rule.setContent {
            Box(Modifier) {
                LiveScreen(repository, session, services, onOpen = {})
                Box(Modifier.align(Alignment.TopCenter)) {
                    TopNav(
                        TopTab.Live,
                        onSelect = {},
                        account = AccountBadge("A"),
                        contentEntry = session.rowsEntry,
                        cornerEntry = session.servicesEntry.takeIf { session.servicesShown },
                    )
                }
            }
        }
        rule.waitUntil(LOAD_MILLIS) { rule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
    }

    private fun press(key: Key) {
        rule.onAllNodes(isFocused()).onFirst().performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    private fun rows(service: String) = rule.onAllNodes(hasText("LIVE ON $service"))

    private val button get() = rule.onAllNodes(hasContentDescription("Services on the Live tab", substring = true)).onFirst()

    private fun toggle(name: String) = rule.onAllNodes(hasContentDescription("$name on the Live tab")).onFirst()

    @Test
    fun aServiceIsLeftOutAndBroughtBackFromTheMenu() {
        show(ContentSource.Twitch, kick)
        rows("TWITCH").assertCountEquals(1)
        rows("KICK").assertCountEquals(1)
        press(Key.DirectionUp)
        button.assertIsFocused()
        press(Key.DirectionCenter)
        toggle("Twitch").assertIsFocused()
        press(Key.DirectionCenter)
        rows("TWITCH").assertCountEquals(0)
        rows("KICK").assertCountEquals(1)
        toggle("Twitch").assertIsFocused()
        press(Key.DirectionDown)
        toggle("Kick").assertIsFocused()
        // The last one stays.
        press(Key.DirectionCenter)
        assertEquals(setOf<VideoService>(kick), services.current.value)
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        rows("TWITCH").assertCountEquals(1)
        toggle("Twitch").assertIsFocused()
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        button.assertIsFocused()
    }

    @Test
    fun upFromTheFirstRowPassesTheButtonToTheBarAndDownComesBack() {
        show(ContentSource.Twitch, kick)
        press(Key.DirectionUp)
        button.assertIsFocused()
        press(Key.DirectionUp)
        rule.onAllNodes(hasContentDescription("Live") and isFocused()).assertCountEquals(1)
        press(Key.DirectionDown)
        aCardHasTheFocus()
        press(Key.DirectionUp)
        press(Key.DirectionDown)
        aCardHasTheFocus()
    }

    @Test
    fun pluginsAloneFillTheTabAndTakeTheFocus() {
        show(kick, rumble)
        rows("KICK").assertCountEquals(1)
        rows("RUMBLE").assertCountEquals(1)
        aCardHasTheFocus()
    }

    @Test
    fun rowsWithNothingLiveLeaveRoomForTheOnesBelow() {
        show(*(quiet + rumble).toTypedArray())
        rule.waitUntil(LOAD_MILLIS) { rows("RUMBLE").fetchSemanticsNodes().size == 1 }
    }

    @Test
    fun aTabWithNothingLiveSaysSo() {
        services.offer(quiet)
        rule.setContent { LiveScreen(repository, session, services, onOpen = {}) }
        rule.waitUntil(LOAD_MILLIS) { rule.onAllNodes(hasText("Nothing is live right now.")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun oneServiceHasNoMenu() {
        show(kick)
        rule.onAllNodes(hasContentDescription("Services on the Live tab", substring = true)).assertCountEquals(0)
    }

    // Neither the button nor the bar.
    private fun aCardHasTheFocus() {
        rule.waitUntil(LOAD_MILLIS) { rule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(isFocused() and hasContentDescription("Services on the Live tab", substring = true)).assertCountEquals(0)
        rule.onAllNodes(isFocused() and hasContentDescription("Live")).assertCountEquals(0)
    }

    private companion object {
        const val LOAD_MILLIS = 8_000L
    }
}
