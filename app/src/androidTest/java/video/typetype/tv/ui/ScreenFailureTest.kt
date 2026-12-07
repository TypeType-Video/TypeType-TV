package video.typetype.tv.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.resources.R
import video.typetype.tv.ui.util.UiLink
import video.typetype.tv.ui.util.UiMessage
import video.typetype.tv.ui.components.ScreenFailure

class ScreenFailureTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun retryInvokesTheCallback() {
        var retries = 0
        rule.setContent { ScreenFailure(UiMessage(R.string.login_error_network), onRetry = { retries++ }) }
        rule.onNodeWithText(context.getString(R.string.state_retry)).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun showsTheTitleAndTheMessage() {
        rule.setContent { ScreenFailure(UiMessage(R.string.login_error_network, "req-42"), onRetry = {}) }
        rule.onNodeWithText(context.getString(R.string.load_error_title)).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.login_error_network), substring = true).assertIsDisplayed()
    }

    @Test
    fun aVideoYoutubeBlocksShowsItsYoutubeCodeAndNoRetry() {
        val link = UiLink(YOUTUBE, R.string.youtube_block_scan, R.string.youtube_block_qr_description, retry = false)
        rule.setContent { ScreenFailure(UiMessage(R.string.youtube_block_age, link = link), onRetry = {}) }
        rule.onNodeWithContentDescription(context.getString(R.string.youtube_block_qr_description)).assertIsDisplayed()
        rule.onNodeWithText(YOUTUBE).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.state_retry)).assertDoesNotExist()
    }

    @Test
    fun aVideoNeedingAGoogleAccountKeepsRetryUnderItsCode() {
        val link = UiLink(CONNECT, R.string.youtube_connect_scan, R.string.youtube_connect_qr_description, retry = true)
        rule.setContent { ScreenFailure(UiMessage(R.string.youtube_block_google_account, link = link), onRetry = {}) }
        rule.onNodeWithText(context.getString(R.string.youtube_connect_scan)).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.state_retry)).assertIsDisplayed()
    }

    private companion object {
        const val YOUTUBE = "https://www.youtube.com/watch?v=abc"
        const val CONNECT = "https://tv.example/youtube-session"
    }
}
