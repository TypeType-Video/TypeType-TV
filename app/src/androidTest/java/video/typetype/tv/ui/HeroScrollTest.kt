package video.typetype.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import video.typetype.tv.data.MockContentRepository
import video.typetype.tv.data.device.HomeServices
import video.typetype.tv.data.device.MemoryDeviceStore
import video.typetype.tv.ui.home.HomeScreen
import video.typetype.tv.ui.home.HomeSession

// With the system animations off a scroll takes a single frame, so a wrong one shows as a flicker of the whole page.
@OptIn(ExperimentalTestApi::class)
class HeroScrollTest {
    private object NoAnimations : MotionDurationScale {
        override val scaleFactor = 0f
    }

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>(effectContext = NoAnimations)

    private fun node(text: String) = rule.onAllNodes(hasText(text)).onFirst()

    private val rowTop get() = node("CONTINUE WATCHING").fetchSemanticsNode().positionInRoot.y

    @Test
    fun thePageStaysStillWhileTheFocusMovesAroundTheHero() {
        rule.setContent {
            HomeScreen(MockContentRepository(0), HomeSession(), HomeServices(MemoryDeviceStore()), onOpen = {}, onPlay = {})
        }
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("More info")).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
        val rest = rowTop
        rule.mainClock.autoAdvance = false
        press("Resume", Key.DirectionRight, rest)
        press("More info", Key.DirectionLeft, rest)
        press("Resume", Key.DirectionUp, rest)
        press("Refresh", Key.DirectionDown, rest)
        node("Resume").assertIsFocused()

        // Into the first row and back: the page goes to the row, then straight to the top.
        node("Resume").performKeyInput { pressKey(Key.DirectionDown, 1) }
        repeat(FRAMES) { rule.mainClock.advanceTimeByFrame() }
        val onRow = rowTop
        assertTrue("the row scrolls up", onRow < rest)
        rule.onAllNodes(isFocused()).onFirst().performKeyInput { pressKey(Key.DirectionUp, 1) }
        repeat(FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            val top = rowTop
            assertTrue("frame $it on the way up is at $top", abs(top - onRow) < 0.5f || abs(top - rest) < 0.5f)
        }
        assertEquals(rest, rowTop, 0.5f)
    }

    private fun press(from: String, key: Key, rest: Float) {
        node(from).assertIsFocused()
        node(from).performKeyInput { pressKey(key, 1) }
        repeat(FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            assertEquals("frame $it after $key on $from", rest, rowTop, 0.5f)
        }
    }

    private companion object {
        const val FRAMES = 20
    }
}
