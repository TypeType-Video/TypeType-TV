package video.typetype.tv.playback

import dev.typetype.player.PlaybackWindow
import dev.typetype.player.PlaybackWindowRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import video.typetype.tv.data.api.SabrApi
import video.typetype.tv.data.dto.SabrSessionDto
import video.typetype.tv.data.net.ApiClient
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.RetryPolicy

class YoutubeRepairLoaderTest {
    private val server = MockWebServer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tuple = PlaybackTuple(videoItag = 137, audioItag = 140, audioTrackId = null, height = 1080)
    private val repair = MutableStateFlow(false)
    private val shown = mutableListOf<Boolean>()
    private var refusals = 0
    private var recovering = true
    private var seeks = 0

    @Volatile
    private var lost = false

    @Before
    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.endsWith("/seek") -> if (seeks++ == 0) refusal() else json(404, """{"error":"gone"}""")
                    path.endsWith("/position") || path.endsWith("/prefetch") -> json(200, "{}")
                    path.endsWith("/s1/segments") && lost -> json(202, """{"ready":false,"terminalError":"refused","recoveryAction":"retry_fresh_session"}""")
                    path.endsWith("/segments") -> json(200, ready(path.substringAfter("playback/").substringBefore("/segments")))
                    refusals > 0 -> {
                        refusals--
                        shown += repair.value
                        refusal()
                    }
                    else -> json(200, """{"sessionId":"fresh","generation":7,"ready":true}""")
                }
            }
        }
        server.start()
    }

    @After
    fun stop() {
        scope.cancel()
        server.shutdown()
    }

    private fun refusal() = json(503, """{"code":"provider_access_blocked","recovering":$recovering,"retryAfterMs":500}""")

    private fun json(status: Int, body: String) = MockResponse().setResponseCode(status).setBody(body)

    private fun generation(id: String) = if (id == "fresh") 7 else 1

    private fun track(itag: Int, id: String) =
        """{"mime":"video/mp4","initUrl":"/api/sabr/playback/$id/$itag/init?generation=${generation(id)}","segments":[{"url":"/api/sabr/playback/$id/$itag/segment/0?generation=${generation(id)}","startMs":0,"durationMs":5000}]}"""

    private fun ready(id: String) =
        """{"sessionId":"$id","generation":${generation(id)},"ready":true,"durationMs":60000,"audio":${track(140, id)},"video":${track(137, id)}}"""

    private val session = SabrSession("video1", tuple, SabrSessionDto(sessionId = "s1", generation = 1, ready = true))

    private fun loader(deadlineMillis: Long = 20_000L): SabrWindowLoader {
        val api = SabrApi(ApiClient(server.url("/api/"), OkHttpClient(), retry = RetryPolicy.NONE))
        return SabrWindowLoader(api, session, SabrWindowMapper(server.url("/api/")), scope, 40, deadlineMillis, youtubeRepair = repair)
    }

    private fun SabrWindowLoader.next(): Result<PlaybackWindow> = runBlocking {
        val window = CompletableDeferred<Result<PlaybackWindow>>()
        load({ PlaybackWindowRequest(positionUs = 5_000_000L, bufferedRanges = emptyList()) }) { window.complete(it) }
        withTimeout(20_000) { window.await() }
    }

    @Test
    fun aRepairDuringPlaybackIsWaitedOutPastTheDeadlineWithoutCostingARecovery() {
        val loader = loader(deadlineMillis = 900)
        runBlocking { loader.firstWindow(0) }
        lost = true
        refusals = 5

        assertTrue(loader.next().isSuccess)

        assertEquals("fresh", session.sessionId)
        assertEquals(listOf(false, true, true, true, true), shown)
        assertFalse(repair.value)
        session.adopt(SabrSessionDto(sessionId = "s3", generation = 1), replacement = true)
        assertTrue(session.canRecover())
    }

    @Test
    fun aSeekDuringTheRepairGoesOnInAFreshSession() {
        val loader = loader()
        runBlocking { loader.firstWindow(0) }
        refusals = 2
        val window = CompletableDeferred<Result<PlaybackWindow>>()

        loader.seek(60_000_000L) { window.complete(it) }

        assertTrue(runBlocking { withTimeout(20_000) { window.await() } }.isSuccess)
        assertEquals("fresh", session.sessionId)
        assertEquals(2, seeks)
    }

    @Test
    fun aServerThatCannotRepairIsReported() {
        val loader = loader()
        runBlocking { loader.firstWindow(0) }
        lost = true
        refusals = 1
        recovering = false

        val failure = loader.next().exceptionOrNull() as ApiException

        assertEquals("provider_access_blocked", failure.failure.code)
        assertFalse(failure.failure.recovering)
    }

    @Test
    fun theOpeningIsHandedBackAtOnceSoTheOpeningScreenWaits() {
        lost = true
        refusals = 1
        try {
            runBlocking { withTimeout(5_000) { loader().firstWindow(0) } }
            fail("expected a refusal")
        } catch (error: ApiException) {
            assertTrue(error.failure.recovering)
        }
    }
}
