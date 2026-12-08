package video.typetype.tv.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import video.typetype.tv.data.dto.StreamDto
import video.typetype.tv.data.dto.VideoStreamDto

class PluginSourceTest {
    private fun file(height: Int, url: String = "/plugins/media/pm1.token/$height.mp4") =
        VideoStreamDto(mimeType = "video/mp4", height = height, url = url)

    private fun stream(vararg heights: Int, hls: String = "") =
        StreamDto(hlsUrl = hls, videoStreams = heights.map { file(it) })

    @Test
    fun `a playlist wins over the files`() {
        val picked = PluginSource.pick(stream(720, hls = "/plugins/media/pm1.token/master.m3u8"), null)

        assertEquals(PluginSource.Playlist("/plugins/media/pm1.token/master.m3u8"), picked)
    }

    @Test
    fun `without a playlist the tallest file within the default cap plays`() {
        assertEquals(PluginSource.File("/plugins/media/pm1.token/1080.mp4", 1080), PluginSource.pick(stream(240, 1440, 1080, 480), null))
    }

    @Test
    fun `the viewer's quality caps the file`() {
        assertEquals(720, (PluginSource.pick(stream(1080, 720, 360), 720) as PluginSource.File).height)
    }

    @Test
    fun `the smallest file plays when every file is taller than the cap`() {
        assertEquals(1440, (PluginSource.pick(stream(2160, 1440), 1080) as PluginSource.File).height)
    }

    @Test
    fun `files the server did not sign are never played`() {
        val stream = StreamDto(videoStreams = listOf(file(720, url = "https://video.example/720.mp4")))

        assertNull(PluginSource.pick(stream, null))
    }
}
