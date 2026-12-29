package video.typetype.tv.data.remote

import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import video.typetype.tv.data.HomeContent
import video.typetype.tv.data.api.TypeTypeApi
import video.typetype.tv.data.net.ApiClient
import video.typetype.tv.data.net.RetryPolicy

class HomeRecommenderTest {
    private lateinit var server: MockWebServer
    private lateinit var api: TypeTypeApi
    private val paths = mutableListOf<String>()
    private var home = page(rows = true)
    private var accountEnabled = true
    private var settings = "{}"
    private var feed = "{}"
    private var homeDelayMillis = 0L

    private fun item(id: String) =
        """{"id":"$id","title":"Video $id","url":"https://www.youtube.com/watch?v=$id","uploaderName":"C","uploaderUrl":"https://www.youtube.com/channel/UC$id","duration":300,"shortDescription":"About $id"}"""

    private fun page(rows: Boolean, preparing: Boolean = false, ids: List<String> = listOf("a", "b", "c", "d", "e", "f")): String {
        val items = ids.joinToString(",", transform = ::item)
        val rowJson = if (!rows) "" else {
            val urls = ids.joinToString(",") { "\"https://www.youtube.com/watch?v=$it\"" }
            ""","rows":[{"id":"continue","title":"Continue watching","reason":"continue","videoUrls":[$urls]},""" +
                """{"id":"topic","title":"Because you watched X","reason":"watched","videoUrls":[$urls]}]"""
        }
        return """{"items":[$items],"nextCursor":"next","hasMore":true${if (preparing) ",\"preparing\":true" else ""}$rowJson}"""
    }

    @Before
    fun start() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty().substringBefore('?').removePrefix("/api/")
                synchronized(paths) { paths += path }
                val body = when (path) {
                    "recommendations/home" -> home
                    "settings" -> settings
                    "subscriptions/feed" -> feed
                    "recommendations/settings" -> """{"enabled":$accountEnabled}"""
                    "history", "trending", "watch-later", "favorites", "blocked/channels", "blocked/videos" -> "[]"
                    else -> "{}"
                }
                val delay = if (path == "recommendations/home") homeDelayMillis else 0L
                return MockResponse().setResponseCode(200).setBody(body).setHeadersDelay(delay, TimeUnit.MILLISECONDS)
            }
        }
        server.start()
        api = TypeTypeApi(ApiClient(server.url("/api/"), OkHttpClient(), retry = RetryPolicy.NONE))
    }

    @After
    fun stop() {
        server.shutdown()
    }

    private val texts = object : TextProvider {
        override fun text(id: Int): String = "t$id"
    }

    private fun loader(offered: Boolean): HomeLoader {
        val settings = RemoteUserSettings(api)
        return HomeLoader(
            api = api,
            filter = ContentFilter(api, settings),
            branding = DeArrowBranding(api, server.url("/api/"), settings),
            texts = texts,
            recommenderOffered = offered,
            recommendationsWaitMillis = 300,
        )
    }

    private fun load(offered: Boolean): HomeContent = runBlocking { loader(offered).load() }

    private fun asked(path: String) = synchronized(paths) { paths.count { it == path } }

    @Test
    fun withoutTheRecommenderTheHomeIsUnchangedAndAsksNothingMore() {
        val content = load(offered = false)
        assertNull(content.recommended)
        assertTrue(content.shelves.any { it.id == "recommended" })
        assertEquals(0, asked("recommendations/settings"))
        assertEquals(1, asked("recommendations/home"))
    }

    @Test
    fun rowsFromTheFirstAnswerTakeThePlainShelfPlace() {
        val content = load(offered = true)
        assertNotNull(content.recommended)
        val rows = content.recommended!!
        assertEquals(listOf("recommended-topic"), rows.shelves.map { it.id })
        assertEquals("next", rows.cursor)
        assertFalse(rows.pending)
        assertFalse(content.shelves.any { it.id == "recommended" })
        assertEquals(1, asked("recommendations/home"))
        assertEquals(0, asked("recommendations/settings"))
    }

    @Test
    fun shelvesStartAtTwentyVideos() {
        home = page(rows = true, ids = (1..30).map { "v$it" })
        val rows = load(offered = true).recommended!!
        assertEquals(20, rows.shelves.single().videos.size)
    }

    @Test
    fun aFallbackWhileTheAccountHasTheRecommenderOnIsPending() {
        home = page(rows = false)
        val rows = load(offered = true).recommended!!
        assertTrue(rows.pending)
        assertTrue(rows.shelves.isEmpty())
        assertEquals("recommended", rows.fallback?.id)
        assertEquals(1, asked("recommendations/settings"))
    }

    @Test
    fun hiddenContinueWatchingStaysOutOfTheHero() {
        val urls = { ids: List<String> -> ids.joinToString(",") { "\"https://www.youtube.com/watch?v=$it\"" } }
        home = """{"items":[${listOf("seen", "new1", "new2").joinToString(",", transform = ::item)}],"rows":[
            {"id":"again","title":"Continue","reason":"continue","videoUrls":[${urls(listOf("seen"))}]},
            {"id":"topic","title":"Topic","reason":"topic","videoUrls":[${urls(listOf("new1", "new2"))}]}]}"""
        assertTrue(load(offered = true).featured.any { it.title == "Video seen" })

        settings = """{"hideContinueWatching":true}"""
        val hero = load(offered = true).featured
        assertTrue(hero.isNotEmpty())
        assertFalse(hero.any { it.title == "Video seen" })
    }

    @Test
    fun theHeroShowsFollowedChannelsWhileThePageIsBuilt() {
        home = page(rows = false, preparing = true)
        feed = """{"videos":[${item("followed")}]}"""
        assertEquals(listOf("Video followed"), load(offered = true).featured.map { it.title })
    }

    @Test
    fun preparingNeedsNoSettingsCheck() {
        home = page(rows = false, preparing = true)
        assertTrue(load(offered = true).recommended!!.pending)
        assertEquals(0, asked("recommendations/settings"))
    }

    @Test
    fun anAccountWithTheRecommenderOffKeepsThePlainShelf() {
        home = page(rows = false)
        accountEnabled = false
        val content = load(offered = true)
        assertNull(content.recommended)
        assertTrue(content.shelves.any { it.id == "recommended" })
    }

    @Test
    fun aRetryOrASliceAsksOnlyForTheRecommendations() = runBlocking {
        val homeLoader = loader(offered = true)
        synchronized(paths) { paths.clear() }
        val slice = homeLoader.recommendedRows("next")
        assertEquals(listOf("recommendations/home"), synchronized(paths) { paths.filterNot { it.startsWith("blocked") || it == "settings" } })
        assertEquals(listOf("recommended-topic"), slice.shelves.map { it.id })
        assertFalse(slice.pending)
        home = page(rows = false)
        assertTrue(homeLoader.recommendedRows(null).pending)
    }

    @Test
    fun slowRecommendationsDoNotHoldTheHomeBack() {
        homeDelayMillis = 3_000
        feed = """{"videos":[${item("followed")}]}"""
        val started = System.nanoTime()
        val content = load(offered = true)
        assertTrue(System.nanoTime() - started < TimeUnit.MILLISECONDS.toNanos(2_000))
        assertTrue(content.recommended!!.pending)
        assertEquals(listOf("Video followed"), content.featured.map { it.title })
        assertTrue(content.shelves.any { it.id == "subscriptions" })
    }

    @Test
    fun withoutTheRecommenderLateVideosArriveAsThePlainShelf() = runBlocking {
        homeDelayMillis = 3_000
        val homeLoader = loader(offered = false)
        assertTrue(homeLoader.load().recommended!!.pending)
        homeDelayMillis = 0
        val arrived = homeLoader.recommendedRows(null)
        assertEquals(listOf("recommended"), arrived.shelves.map { it.id })
        assertFalse(arrived.pending)
    }

    @Test
    fun lateRowsOfAnAccountWithTheRecommenderOffArriveAsThePlainShelf() = runBlocking {
        home = page(rows = false)
        accountEnabled = false
        val arrived = loader(offered = true).recommendedRows(null)
        assertEquals(listOf("recommended"), arrived.shelves.map { it.id })
        assertFalse(arrived.pending)
    }
}
