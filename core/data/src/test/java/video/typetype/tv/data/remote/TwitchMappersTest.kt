package video.typetype.tv.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import video.typetype.tv.data.LiveRecording
import video.typetype.tv.data.dto.TwitchArchiveDto
import video.typetype.tv.data.dto.TwitchStreamDto
import video.typetype.tv.data.dto.TwitchUserDto

class TwitchMappersTest {
    private val user = TwitchUserDto(id = "1", login = "Someone", displayName = "Someone")

    @Test
    fun aLiveKeepsItsRecordingAndWhenItStarted() {
        val live = TwitchStreamDto(user = user, archive = TwitchArchiveDto("42", "2026-12-10T20:00:00Z")).toVideo()
        assertEquals(LiveRecording("https://www.twitch.tv/videos/42", 1_796_932_800_000L), live.liveRecording)
    }

    @Test
    fun aLiveWithoutARecordingHasNone() {
        assertNull(TwitchStreamDto(user = user).toVideo().liveRecording)
        assertNull(TwitchStreamDto(user = user, archive = TwitchArchiveDto()).toVideo().liveRecording)
    }
}
