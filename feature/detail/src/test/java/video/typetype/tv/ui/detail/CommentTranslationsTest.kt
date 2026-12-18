package video.typetype.tv.ui.detail

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import video.typetype.tv.data.Comment
import video.typetype.tv.data.MockContentRepository
import java.io.IOException

class CommentTranslationsTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val asked = mutableListOf<Pair<String, String>>()
    private var answer: () -> String = { "Bonjour" }
    private val translations = CommentTranslations(scope) { text, language ->
        asked += text to language
        answer()
    }

    private fun comment(text: String) = Comment("c", "a", null, text, "", 0L, "", false, false, 0, null)

    @Test
    fun theOriginalComesBackAndTheTranslationIsNotAskedTwice() {
        val comment = comment("Hello")
        translations.toggle(comment, "fr")
        assertEquals(TranslationState.Translated("Bonjour"), translations.stateOf(comment))
        translations.toggle(comment, "fr")
        assertEquals(TranslationState.Original, translations.stateOf(comment))
        translations.toggle(comment, "fr")
        assertEquals(TranslationState.Translated("Bonjour"), translations.stateOf(comment))
        assertEquals(listOf("Hello" to "fr"), asked)
    }

    @Test
    fun aCommentAlreadyInTheLanguageSaysSo() {
        val comment = comment("Bonjour")
        translations.toggle(comment, "fr")
        assertEquals(TranslationState.SameLanguage, translations.stateOf(comment))
    }

    @Test
    fun aFailureCanBeTriedAgain() {
        val comment = comment("Hello")
        answer = { throw IOException("offline") }
        translations.toggle(comment, "fr")
        assertEquals(TranslationState.Failed, translations.stateOf(comment))
        answer = { "Bonjour" }
        translations.toggle(comment, "fr")
        assertEquals(TranslationState.Translated("Bonjour"), translations.stateOf(comment))
    }

    @Test
    fun onlyYouTubeCommentsAreTranslated() {
        fun state(url: String) = CommentsState(url, MockContentRepository(0), scope)
        assertNotNull(state("https://www.youtube.com/watch?v=abc").translations)
        assertNull(state("https://www.bilibili.com/video/BV1Vx421976K").translations)
    }
}
