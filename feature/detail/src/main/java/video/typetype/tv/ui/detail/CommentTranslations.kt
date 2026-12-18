package video.typetype.tv.ui.detail

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import video.typetype.tv.data.Comment
import java.io.IOException

sealed interface TranslationState {
    data object Original : TranslationState
    data object Loading : TranslationState
    data class Translated(val text: String) : TranslationState
    data object SameLanguage : TranslationState
    data object Failed : TranslationState
}

@Stable
class CommentTranslations(
    private val scope: CoroutineScope,
    private val translate: suspend (text: String, language: String) -> String,
) {
    private val states = mutableStateMapOf<String, TranslationState>()
    private val translated = mutableMapOf<String, TranslationState>()

    fun stateOf(comment: Comment): TranslationState = states[comment.id] ?: TranslationState.Original

    fun toggle(comment: Comment, language: String) {
        when (stateOf(comment)) {
            TranslationState.Loading, TranslationState.SameLanguage -> Unit
            is TranslationState.Translated -> states.remove(comment.id)
            TranslationState.Original, TranslationState.Failed -> show(comment, language)
        }
    }

    private fun show(comment: Comment, language: String) {
        translated[comment.id]?.let {
            states[comment.id] = it
            return
        }
        states[comment.id] = TranslationState.Loading
        scope.launch {
            states[comment.id] = try {
                val text = translate(comment.text, language)
                val state = if (text == comment.text) TranslationState.SameLanguage else TranslationState.Translated(text)
                state.also { translated[comment.id] = it }
            } catch (error: IOException) {
                TranslationState.Failed
            }
        }
    }
}
