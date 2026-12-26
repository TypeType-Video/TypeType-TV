package video.typetype.tv.ui.remote

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import video.typetype.tv.data.Channel
import video.typetype.tv.data.RemoteVideo
import video.typetype.tv.data.Video
import video.typetype.tv.navigation.MockNavigator
import video.typetype.tv.navigation.Route
import video.typetype.tv.ui.search.SearchSession

class RemoteRoutesTest {
    private val navigator = MockNavigator()
    private val search = SearchSession()
    private val routes = RemoteRoutes().apply { bind(navigator, search) }

    private fun receive(text: String, shortLink: String? = null) = runBlocking { routes.receive(text) { shortLink } }

    @Test
    fun aLinkSentByAPhoneOpensItsPage() {
        receive("https://youtu.be/dQw4w9WgXcQ")
        assertEquals(Route.Player("https://www.youtube.com/watch?v=dQw4w9WgXcQ"), navigator.current)
        receive("https://www.youtube.com/@Handle")
        assertEquals(Route.Channel("https://www.youtube.com/@Handle"), navigator.current)
        receive("https://www.nicovideo.jp/mylist/20661414")
        assertEquals(Route.Playlist("https://www.nicovideo.jp/mylist/20661414"), navigator.current)
    }

    @Test
    fun aShortLinkOpensThePageTheServerFinds() {
        receive("https://b23.tv/AbC123x", "https://www.bilibili.com/video/BV1xx411c7mD")
        assertEquals(Route.Player("https://www.bilibili.com/video/BV1xx411c7mD"), navigator.current)
    }

    @Test
    fun wordsAndUnknownLinksAreSearched() {
        for (text in listOf("cats", "sm9", "https://example.com/page", "https://b23.tv/AbC123x")) {
            receive(text)
            assertEquals(Route.Search, navigator.current)
            assertEquals(text, search.query)
        }
    }

    @Test
    fun aQueuedVideoPlaysAtOnceWhenNothingPlaysAndWaitsOtherwise() {
        val first = video("https://www.youtube.com/watch?v=a")
        routes.enqueue(first, next = false)
        assertEquals(Route.Player(first.id, preview = first), navigator.current)
        assertEquals(emptyList<Video>(), routes.queue.videos)
        val second = video("https://www.youtube.com/watch?v=b")
        val third = video("https://www.youtube.com/watch?v=c")
        routes.enqueue(second, next = false)
        routes.enqueue(third, next = true)
        assertEquals(Route.Player(first.id, preview = first), navigator.current)
        assertEquals(listOf(third, second), routes.queue.videos)
    }

    @Test
    fun aVideoSentWithItsPlaceStartsThere() {
        val url = "https://www.youtube.com/watch?v=a"
        routes.open(url, positionMs = 150_000)
        assertEquals(Route.Player(url, startMs = 150_000), navigator.current)
        val playing = FakePlayback(RemoteVideo(url, "Title", "Channel", null))
        routes.open(url, positionMs = 30_000, playing = playing)
        assertEquals(listOf("seek 30000", "play"), playing.calls)
        assertEquals(Route.Player(url, startMs = 150_000), navigator.current)
        routes.open("https://www.youtube.com/watch?v=b", playing = playing)
        assertEquals(Route.Player("https://www.youtube.com/watch?v=b"), navigator.current)
    }

    private class FakePlayback(override val video: RemoteVideo?) : RemotePlayback {
        val calls = mutableListOf<String>()
        override val positionMs = 0L
        override val durationMs = 0L
        override val playing = false

        override fun play() { calls += "play" }

        override fun pause() { calls += "pause" }

        override fun seekTo(positionMs: Long) { calls += "seek $positionMs" }

        override fun skip(deltaMs: Long) { calls += "skip $deltaMs" }
    }

    private fun video(url: String) = Video(url, "Title", Channel("", "Channel", "", ""), 60, genre = "", description = "")
}
