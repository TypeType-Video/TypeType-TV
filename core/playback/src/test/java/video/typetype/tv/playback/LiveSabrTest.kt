package video.typetype.tv.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.dto.AudioStreamDto
import video.typetype.tv.data.dto.StreamDto
import video.typetype.tv.data.dto.VideoStreamDto

class LiveSabrTest {
    private var now = 1_000L
    private val url = "https://www.youtube.com/watch?v=aaaaaaaaaaa"
    private val audio = AudioStreamDto(itag = 140, codec = "mp4a.40.2", mimeType = "audio/mp4", deliveryMethod = "sabr")

    private fun video(itag: Int, width: Int, height: Int) =
        VideoStreamDto(itag = itag, codec = "vp9", width = width, height = height, deliveryMethod = "sabr")

    private fun live(vararg videos: VideoStreamDto) =
        StreamDto(isLive = true, hlsUrl = "/live.m3u8", videoOnlyStreams = videos.toList(), audioStreams = listOf(audio))

    private val uhd = live(video(248, 1920, 1080), video(313, 3840, 2160))

    @Test
    fun onlyALiveAboveItsPlaylistUsesSabr() {
        val sabr = LiveSabr(FakeCodecSupport(), clock = { now })

        assertTrue(sabr.suits(url, uhd))
        assertFalse(sabr.suits(url, live(video(248, 1920, 1080))))
        assertFalse(sabr.suits(url, uhd.copy(isLive = false)))
        assertFalse(sabr.suits(url, null))
    }

    @Test
    fun aScreenOrADecoderLimitedTo1080KeepsThePlaylist() {
        val sabr = LiveSabr(FakeCodecSupport(rejects = { it.height > 1080 }), clock = { now })

        assertFalse(sabr.suits(url, uhd))
    }

    @Test
    fun aRefusedLiveKeepsItsPlaylistForAWhile() {
        val sabr = LiveSabr(FakeCodecSupport(), clock = { now })

        sabr.refuse(url)
        assertFalse(sabr.suits(url, uhd))
        now += 5 * 60_000L
        assertTrue(sabr.suits(url, uhd))
    }

    @Test
    fun aSlowConnectionKeepsThePlaylistUnlessMoreIsAskedFor() {
        val slow = LiveSabr(FakeCodecSupport(), { 8_000_000L }) { now }
        val fast = LiveSabr(FakeCodecSupport(), { 30_000_000L }) { now }

        assertFalse(slow.suits(url, uhd))
        assertFalse(slow.suits(url, uhd, maxHeight = 720))
        assertTrue(slow.suits(url, uhd, maxHeight = 2160))
        assertTrue(fast.suits(url, uhd))
        assertFalse(fast.suits(url, uhd, maxHeight = 720))
    }

    @Test
    fun aScreenReporting1080KeepsThePlaylistInAutoButAllowsExplicitFourK() {
        val tv = LiveSabr(FakeCodecSupport(), { 30_000_000L }, ScreenHeight { 1080 }) { now }

        assertFalse(tv.suits(url, uhd))
        assertTrue(tv.suits(url, uhd, maxHeight = 2160))
    }
}
