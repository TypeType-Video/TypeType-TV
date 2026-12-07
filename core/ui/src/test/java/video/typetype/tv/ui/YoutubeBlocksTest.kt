package video.typetype.tv.ui

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.RawResponse
import video.typetype.tv.resources.R
import video.typetype.tv.ui.util.describeLoadFailure

class YoutubeBlocksTest {
    private fun answer(status: Int, body: String) = RawResponse(status, body, "req", null).toFailure(Json)

    @Test
    fun aVideoYoutubeBlocksSaysWhyAndShowsItsYoutubePageWithoutRetry() {
        val message = describeLoadFailure(
            ApiException(answer(403, """{"code":"age_restricted","youtubeUrl":"https://www.youtube.com/watch?v=abc"}""")),
        )

        assertEquals(R.string.youtube_block_age, message.textRes)
        assertEquals("https://www.youtube.com/watch?v=abc", message.link?.url)
        assertFalse(message.link?.retry ?: true)
        assertFalse(message.transient)
    }

    @Test
    fun aVideoNeedingAGoogleAccountShowsThePageThatConnectsOneAndKeepsRetry() {
        val failure = answer(400, """{"code":"youtube_session_required","youtubeUrl":"https://www.youtube.com/watch?v=abc"}""")
            .copy(youtubeConnectUrl = "https://tv.example/youtube-session")

        val message = describeLoadFailure(ApiException(failure))

        assertEquals(R.string.youtube_block_google_account, message.textRes)
        assertEquals("https://tv.example/youtube-session", message.link?.url)
        assertTrue(message.link?.retry ?: false)
    }

    @Test
    fun onlyAYoutubeWatchPageIsEverShown() {
        val message = describeLoadFailure(
            ApiException(answer(404, """{"code":"content_unavailable","youtubeUrl":"https://example.com/watch?v=abc"}""")),
        )

        assertEquals(R.string.load_error_unavailable, message.textRes)
        assertNull(message.link)
    }
}
