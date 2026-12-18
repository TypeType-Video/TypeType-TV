package video.typetype.tv.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import video.typetype.tv.data.Video

@Composable
fun AdvanceAtEndEffect(state: PlayerUiState, session: PlayerSession, next: Video?, autoAdvance: Boolean, onOpenNext: (Video) -> Unit) {
    val advance by rememberUpdatedState(autoAdvance)
    var advanced by remember { mutableStateOf(false) }
    // Keyed on the next video too: one queued from a phone after the end still starts. Only once: the next video
    // leaves the queue as it starts, while this screen may still be on its way out and would see another next.
    LaunchedEffect(state.isEnded, next?.id) {
        if (!state.isEnded) {
            advanced = false
            return@LaunchedEffect
        }
        session.controlsVisible = false
        if (advance && !advanced) {
            next?.let {
                advanced = true
                onOpenNext(it)
            }
        }
    }
}
