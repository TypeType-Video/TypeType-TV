package video.typetype.tv.ui

import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.data.Comment
import video.typetype.tv.data.CommentsPage
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.MockContentRepository
import video.typetype.tv.ui.detail.CommentsState
import video.typetype.tv.ui.player.panel.CommentsPanel

@OptIn(ExperimentalTestApi::class)
class CommentTranslationPanelTest {
    @get:Rule
    val rule = createComposeRule()

    private val repository: ContentRepository = object : ContentRepository by MockContentRepository(0) {
        override suspend fun comments(videoUrl: String, page: String?) =
            CommentsPage(listOf(Comment("1", "Alex", null, "Merci", "", 0L, "", false, false, 2, "p1")), null, false)

        override suspend fun commentReplies(videoUrl: String, repliesPage: String) =
            CommentsPage(listOf(Comment("r", "Sam", null, "De rien", "", 0L, "", false, false, 0, null)), null, false)

        override suspend fun translateComment(text: String, language: String) = "Thank you ($language)"
    }

    private fun show(videoUrl: String) {
        rule.setContent {
            val state = remember { CommentsState(videoUrl, repository, CoroutineScope(Dispatchers.Main)) }
            CommentsPanel(state, onClose = {})
        }
        rule.waitUntil(5_000) { rule.onAllNodes(isFocused() and hasText("Merci")).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun SemanticsNodeInteraction.holdOk() = performKeyInput {
        keyDown(Key.DirectionCenter)
        advanceEventTime(1_000)
        keyUp(Key.DirectionCenter)
    }

    @Test
    fun holdingOkTranslatesTheCommentThenBringsTheOriginalBackWithoutOpeningTheReplies() {
        show("https://www.youtube.com/watch?v=abc")
        rule.onNode(hasContentDescription("Hold OK to translate", substring = true)).assertExists()

        rule.onAllNodes(isFocused()).onFirst().holdOk()
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("Thank you (en-US)")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(hasContentDescription("Hold OK for the original", substring = true)).assertExists()
        rule.onNode(hasText("De rien")).assertDoesNotExist()

        rule.onAllNodes(isFocused()).onFirst().holdOk()
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("Merci")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aCommentOfAnotherServiceOffersNoTranslation() {
        show("https://www.bilibili.com/video/BV1Vx421976K")

        rule.onNode(hasContentDescription("Hold OK", substring = true)).assertDoesNotExist()
    }
}
