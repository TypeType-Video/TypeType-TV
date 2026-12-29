package video.typetype.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.activity.ComponentActivity
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.data.AccountBadge
import video.typetype.tv.data.device.Performance
import video.typetype.tv.data.session.KnownAccount
import video.typetype.tv.navigation.TopTab
import video.typetype.tv.resources.R
import video.typetype.tv.ui.auth.WhoWatchesScreen
import video.typetype.tv.ui.components.TopNav
import video.typetype.tv.ui.util.LocalPerformance

@OptIn(ExperimentalTestApi::class)
class WhoWatchesScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val names = listOf("Lea", "Tom", "Ines", "Hugo", "Nora", "Sam", "Zoe")
    private val chosen = mutableListOf<String>()
    private var added = 0
    private var returned = 0

    private fun text(id: Int, vararg arguments: Any) = rule.activity.getString(id, *arguments)

    private fun show(people: Int, current: String? = null, smooth: Boolean = false) {
        rule.setContent {
            CompositionLocalProvider(LocalPerformance provides Performance(smoothAnimations = smooth)) {
                WhoWatchesScreen(
                    accounts = names.take(people).map { KnownAccount(slot = it, id = it, name = it) },
                    apiBase = "https://example.org/api/".toHttpUrl(),
                    currentSlot = current,
                    lastSlot = "Tom",
                    onChoose = { chosen += it.slot },
                    onAdd = { added++ },
                    onCancel = if (current == null) null else ({ returned++ }),
                )
            }
        }
        rule.waitUntil(TIMEOUT) { rule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun press(key: Key) {
        rule.onNode(isFocused()).performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    private fun assertOn(id: Int, vararg arguments: Any) {
        rule.onNodeWithContentDescription(text(id, *arguments)).assertIsFocused().assertIsDisplayed()
    }

    @Test
    fun atLaunchTheRemoteIsOnTheLastPersonAndOkOpensTheirApp() {
        show(people = 3)
        assertOn(R.string.who_watches_description, "Tom")
        press(Key.DirectionCenter)
        assertEquals(listOf("Tom"), chosen)
    }

    @Test
    fun okPressedTwiceChoosesOnce() {
        show(people = 2, smooth = true)
        press(Key.DirectionCenter)
        press(Key.DirectionCenter)
        rule.waitUntil(TIMEOUT) { chosen.isNotEmpty() }
        assertEquals(listOf("Tom"), chosen)
    }

    @Test
    fun rightReachesAddAfterEveryoneAndLeftComesBackToTheFirst() {
        show(people = names.size, current = "Lea")
        assertOn(R.string.who_watches_current_description, "Lea")
        names.drop(1).forEach {
            press(Key.DirectionRight)
            assertOn(R.string.who_watches_description, it)
        }
        press(Key.DirectionRight)
        assertOn(R.string.who_watches_add_description)
        press(Key.DirectionCenter)
        assertEquals(1, added)
        repeat(names.size) { press(Key.DirectionLeft) }
        assertOn(R.string.who_watches_current_description, "Lea")
    }

    @Test
    fun backReturnsToTheAppBelow() {
        show(people = 2, current = "Lea")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(1, returned)
    }

    @Test
    fun theProfilePictureIsAfterTheLastTab() {
        var opened = 0
        rule.setContent {
            Box(Modifier) {
                Box(Modifier.align(Alignment.TopCenter)) {
                    TopNav(TopTab.Home, onSelect = {}, account = AccountBadge("LE", "Lea"), onAccount = { opened++ })
                }
            }
        }
        val settings = hasContentDescription(text(TopTab.Settings.labelRes))
        rule.onNode(hasContentDescription(text(TopTab.Home.labelRes))).requestFocus()
        repeat(TopTab.entries.indexOf(TopTab.Settings)) { press(Key.DirectionRight) }
        rule.onNode(settings).assertIsFocused()
        press(Key.DirectionRight)
        assertOn(R.string.who_watches_switch_description, "Lea")
        press(Key.DirectionCenter)
        assertEquals(1, opened)
        press(Key.DirectionLeft)
        rule.onNode(settings).assertIsFocused()
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
