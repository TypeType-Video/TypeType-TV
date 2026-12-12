package video.typetype.tv.ui.detail

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import video.typetype.tv.data.HiddenPlace
import video.typetype.tv.data.Video
import video.typetype.tv.data.VideoActivityRepository
import java.io.IOException

// Takes a video out of the row its menu was opened from, or puts it back. Like the library toggles, a change shows at
// once and is undone if the server refuses it.
@Stable
class HidingController(
    private val repository: VideoActivityRepository,
    private val scope: CoroutineScope,
) {
    var hidden by mutableStateOf(false)
        private set

    var failed by mutableStateOf(false)
        private set

    fun setHidden(video: Video, place: HiddenPlace, enabled: Boolean) {
        hidden = enabled
        failed = false
        scope.launch {
            try {
                // The menu may close before the server answers.
                withContext(NonCancellable) { repository.setHidden(video, place, enabled) }
            } catch (failure: IOException) {
                hidden = !enabled
                failed = true
            }
        }
    }
}
