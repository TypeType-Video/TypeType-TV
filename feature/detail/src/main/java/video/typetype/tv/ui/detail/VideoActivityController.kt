package video.typetype.tv.ui.detail

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import video.typetype.tv.data.Video
import video.typetype.tv.data.VideoActivity
import video.typetype.tv.data.VideoActivityRepository
import video.typetype.tv.data.net.ApiException

@Stable
class VideoActivityController(
    private val repository: VideoActivityRepository,
    private val scope: CoroutineScope,
) {
    var activity by mutableStateOf(VideoActivity())
        private set

    var failed by mutableStateOf(false)
        private set

    // False until the library state is known, so a toggle never acts on a guess.
    var loaded by mutableStateOf(false)
        private set

    suspend fun load(video: Video) {
        activity = try {
            repository.activity(video)
        } catch (failure: ApiException) {
            VideoActivity()
        }
        loaded = true
    }

    fun setWatchLater(video: Video, enabled: Boolean) =
        change(activity.copy(watchLater = enabled)) { repository.setWatchLater(video, enabled) }

    fun setLiked(video: Video, enabled: Boolean) =
        change(activity.copy(liked = enabled, disliked = activity.disliked && !enabled)) { repository.setLiked(video, enabled) }

    fun setDisliked(video: Video, enabled: Boolean) =
        change(activity.copy(disliked = enabled, liked = activity.liked && !enabled)) { repository.setDisliked(video, enabled) }

    fun setSubscribed(video: Video, enabled: Boolean) =
        change(activity.copy(subscribed = enabled)) { repository.setSubscribed(video.channel, enabled) }

    private fun change(next: VideoActivity, call: suspend () -> Unit) {
        val previous = activity
        activity = next
        failed = false
        scope.launch {
            try {
                // The menu or the player may close before the server answers.
                withContext(NonCancellable) { call() }
            } catch (failure: ApiException) {
                activity = previous
                failed = true
            }
        }
    }
}
