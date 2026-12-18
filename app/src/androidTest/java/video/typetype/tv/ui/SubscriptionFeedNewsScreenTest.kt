package video.typetype.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.MockCatalog
import video.typetype.tv.data.MockContentRepository
import video.typetype.tv.data.SubscriptionFeedPage
import video.typetype.tv.ui.subscriptions.SubscriptionsScreen
import video.typetype.tv.ui.subscriptions.SubscriptionsSession

@OptIn(ExperimentalTestApi::class)
class SubscriptionFeedNewsScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val newest = MockCatalog.all.take(2)
    private val old = MockCatalog.all.drop(2)

    @Volatile
    private var published = false

    private val repository = object : ContentRepository by MockContentRepository(0) {
        override suspend fun subscriptionFeed(page: String?, groupId: String?, ungrouped: Boolean) =
            if (published) SubscriptionFeedPage(newest + old, null) else SubscriptionFeedPage(old, null, refreshing = true)
    }

    private fun show() {
        rule.setContent { SubscriptionsScreen(session = remember { SubscriptionsSession(repository) }, onOpen = {}, onHidden = {}) }
        rule.waitUntil(TIMEOUT_MILLIS) { shown(old.first().title) }
    }

    private fun shown(description: String) =
        rule.onAllNodes(hasContentDescription(description, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun press(key: Key) {
        rule.onAllNodes(isFocused()).onFirst().performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    private fun assertFocused(description: String) =
        rule.onAllNodes(hasContentDescription(description, substring = true)).onFirst().assertIsFocused()

    @Test
    fun aViewerStillOnTheChannelsGetsTheNewVideosWithoutAsking() {
        show()
        published = true

        rule.waitUntil(TIMEOUT_MILLIS) { shown(newest.first().title) }
        assertFalse(shown(NEWS))
    }

    @Test
    fun aViewerAmongTheVideosKeepsTheirPlaceThenUpAndOkShowTheNewOnes() {
        show()
        press(Key.DirectionDown)
        published = true
        rule.waitUntil(TIMEOUT_MILLIS) { shown(NEWS) }
        assertFocused(old.first().title)
        assertFalse(shown(newest.first().title))

        press(Key.DirectionUp)
        assertFocused(NEWS)
        press(Key.DirectionCenter)

        rule.waitUntil(TIMEOUT_MILLIS) { !shown(NEWS) }
        rule.waitForIdle()
        assertFocused(newest.first().title)
    }

    @Test
    fun backFromFurtherDownLandsOnTheNewVideosButton() {
        show()
        repeat(4) { press(Key.DirectionDown) }
        published = true
        rule.waitUntil(TIMEOUT_MILLIS) { rule.onAllNodes(hasText("Press Back")).fetchSemanticsNodes().isNotEmpty() }

        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.waitUntil(TIMEOUT_MILLIS) {
            rule.onAllNodes(hasContentDescription(NEWS) and isFocused()).fetchSemanticsNodes().isNotEmpty()
        }
        press(Key.DirectionUp)
        assertFocused("All channels")
    }

    private companion object {
        const val NEWS = "2 new videos. OK shows them."
        const val TIMEOUT_MILLIS = 10_000L
    }
}
