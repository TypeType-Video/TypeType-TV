package video.typetype.tv.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import video.typetype.tv.data.LiveRecording
import video.typetype.tv.data.Video
import video.typetype.tv.data.VideoActivityRepository

private const val SAVE_EVERY_MILLIS = 30_000L

object LiveRecordingPosition {
    // The live plays a few seconds behind the broadcaster and the recording starts a few seconds after the stream:
    // saving a little earlier resumes the recording just before what was seen, never after, as the web does.
    private const val BEHIND_MILLIS = 15_000L

    fun at(recording: LiveRecording, nowMillis: Long): Long? =
        if (recording.startedAtMillis <= 0L) null else (nowMillis - recording.startedAtMillis - BEHIND_MILLIS).coerceAtLeast(0L)
}

// Watching a live saves the matching spot of its recording, so opening the recording later goes on from there.
@Composable
fun RecordLiveRecording(video: Video?, player: Player, repository: VideoActivityRepository) {
    val recording = video?.liveRecording ?: return
    val target = remember(video) { video.copy(id = recording.id, isLive = false, liveRecording = null) }
    val played = remember(recording, player) { BooleanArray(1) }
    fun save() {
        LiveRecordingPosition.at(recording, System.currentTimeMillis())?.let { repository.recordPlayback(target, it, false) }
    }
    LaunchedEffect(recording, player) {
        while (true) {
            delay(SAVE_EVERY_MILLIS)
            if (player.isPlaying) {
                played[0] = true
                save()
            }
        }
    }
    DisposableEffect(recording, player) {
        onDispose { if (played[0] || player.isPlaying) save() }
    }
}
