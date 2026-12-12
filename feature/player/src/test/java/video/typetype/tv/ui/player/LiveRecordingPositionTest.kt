package video.typetype.tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import video.typetype.tv.data.LiveRecording

class LiveRecordingPositionTest {
    private val recording = LiveRecording("https://www.twitch.tv/videos/42", 1_000_000L)

    @Test
    fun theRecordingResumesJustBeforeWhatTheLiveShowed() {
        assertEquals(3_585_000L, LiveRecordingPosition.at(recording, 1_000_000L + 3_600_000L))
    }

    @Test
    fun aRecordingJustStartedSavesItsStart() {
        assertEquals(0L, LiveRecordingPosition.at(recording, 1_005_000L))
    }

    @Test
    fun anUnknownStartSavesNothing() {
        assertNull(LiveRecordingPosition.at(recording.copy(startedAtMillis = 0L), 5_000_000L))
    }
}
