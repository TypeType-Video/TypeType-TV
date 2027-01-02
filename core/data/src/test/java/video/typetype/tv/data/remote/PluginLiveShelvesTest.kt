package video.typetype.tv.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import video.typetype.tv.data.PluginService
import video.typetype.tv.data.api.TypeTypeApi
import video.typetype.tv.data.net.ApiClient
import video.typetype.tv.data.net.RetryPolicy

class PluginLiveShelvesTest {
    private lateinit var server: MockWebServer
    private val kick = PluginService(1000, "Kick")
    private val films = PluginService(1001, "Films")

    private fun item(url: String, live: Boolean) =
        """{"id":"$url","title":"T","url":"$url","uploaderName":"C","uploaderUrl":"https://example.com/c","duration":${if (live) 0 else 300},"isLive":$live}"""

    @Before
    fun start() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = when (request.requestUrl?.encodedPath) {
                    "/api/trending" -> when (request.requestUrl?.queryParameter("service")) {
                        "1000" -> "[${item("https://kick.com/a/live", true)},${item("https://kick.com/a/videos/1", false)}]"
                        else -> "[${item("https://films.example/1", false)}]"
                    }
                    "/api/blocked/channels", "/api/blocked/videos" -> "[]"
                    else -> "{}"
                }
                return MockResponse().setBody(body)
            }
        }
        server.start()
    }

    @After
    fun stop() = server.shutdown()

    private fun shelves(services: suspend () -> List<PluginService> = { listOf(kick, films) }): PluginLiveShelves {
        val api = TypeTypeApi(ApiClient(server.url("/api/"), OkHttpClient(), retry = RetryPolicy.NONE))
        val settings = RemoteUserSettings(api)
        return PluginLiveShelves(
            api = api,
            services = services,
            filter = ContentFilter(api, settings),
            branding = DeArrowBranding(api, server.url("/api/"), settings),
            texts = object : TextProvider {
                override fun text(id: Int): String = "t$id"
            },
        )
    }

    @Test
    fun aRowKeepsOnlyTheLivesOfThePlugin() = runBlocking {
        val videos = shelves().load(kick.liveShelfId)?.videos.orEmpty()
        assertEquals(listOf("https://kick.com/a/live"), videos.map { it.id })
        assertTrue(videos.single().isLive)
    }

    @Test
    fun aPluginWithoutLivesGetsNoRow() = runBlocking {
        assertNull(shelves().load(films.liveShelfId))
    }

    @Test
    fun aTwitchRowDoesNotNeedThePlugins() = runBlocking {
        assertNull(shelves { error("asked for the plugins") }.load("twitch-category-chess"))
        assertEquals(0, server.requestCount)
    }
}
