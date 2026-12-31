package video.typetype.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.data.MockContentRepository
import video.typetype.tv.data.Video
import video.typetype.tv.data.device.HomeServices
import video.typetype.tv.data.device.MemoryDeviceStore
import video.typetype.tv.ui.components.LocalVideoPreviews
import video.typetype.tv.ui.components.VideoPreviews
import video.typetype.tv.ui.home.HomeScreen
import video.typetype.tv.ui.home.HomeSession

@OptIn(ExperimentalTestApi::class)
class HeroRotationTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val session = HomeSession()
    private val opened = mutableListOf<Video>()

    // Plays from the moment it is shown and never ends, like the preview of a long video.
    private val endlessPreviews = VideoPreviews { video, onPlaying, modifier ->
        LaunchedEffect(video?.id) { onPlaying(video != null) }
        Box(modifier)
    }

    private val play get() = rule.onAllNodes(hasText("Resume") or hasText("Play")).onFirst()

    private val moreInfo get() = rule.onAllNodes(hasText("More info")).onFirst()

    private val refresh get() = rule.onAllNodes(hasText("Refresh")).onFirst()

    private fun showHome(previews: VideoPreviews?) {
        rule.setContent {
            CompositionLocalProvider(LocalVideoPreviews provides previews) {
                HomeScreen(MockContentRepository(0), session, HomeServices(MemoryDeviceStore()), onOpen = { opened += it }, onPlay = {})
            }
        }
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("More info")).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
        play.assertIsFocused()
        rule.mainClock.autoAdvance = false
    }

    @Test
    fun theFeaturedVideosRotateWithoutPreviews() {
        showHome(previews = null)
        rule.mainClock.advanceTimeBy(10_000)
        assertEquals(1, session.heroIndex)
    }

    @Test
    fun aPreviewThatKeepsPlayingHoldsTheRotationOnlyForAWhile() {
        showHome(endlessPreviews)
        rule.mainClock.advanceTimeBy(20_000)
        assertEquals(0, session.heroIndex)
        rule.mainClock.advanceTimeBy(14_000)
        assertEquals(1, session.heroIndex)
        rule.mainClock.advanceTimeBy(34_000)
        assertEquals(2, session.heroIndex)
    }

    @Test
    fun rightStepsToTheLastFeaturedVideoAndThenToRefresh() {
        showHome(previews = null)
        rule.mainClock.autoAdvance = true
        val featured = checkNotNull(session.content).featured
        play.performKeyInput { pressKey(Key.DirectionRight) }
        moreInfo.assertIsFocused()
        for (index in 1..featured.lastIndex) {
            moreInfo.performKeyInput { pressKey(Key.DirectionRight) }
            rule.runOnIdle { assertEquals(index, session.heroIndex) }
            moreInfo.assertIsFocused()
        }
        moreInfo.performKeyInput { pressKey(Key.DirectionCenter) }
        rule.runOnIdle { assertEquals(listOf(featured.last()), opened) }
        moreInfo.performKeyInput { pressKey(Key.DirectionRight) }
        rule.waitForIdle()
        refresh.assertIsFocused()
        assertEquals(featured.lastIndex, session.heroIndex)
        refresh.performKeyInput { pressKey(Key.DirectionLeft) }
        rule.waitForIdle()
        moreInfo.assertIsFocused()
    }

    @Test
    fun leftStepsBackAndStopsAtTheFirstFeaturedVideo() {
        showHome(previews = null)
        rule.mainClock.autoAdvance = true
        rule.runOnIdle { session.stepHero(1) }
        play.performKeyInput { pressKey(Key.DirectionLeft) }
        rule.runOnIdle { assertEquals(0, session.heroIndex) }
        play.performKeyInput { pressKey(Key.DirectionLeft) }
        rule.runOnIdle { assertEquals(0, session.heroIndex) }
        play.assertIsFocused()
    }
}
