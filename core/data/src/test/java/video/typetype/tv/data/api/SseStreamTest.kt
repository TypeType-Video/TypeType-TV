package video.typetype.tv.data.api

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import video.typetype.tv.data.net.ApiClient
import java.util.concurrent.TimeUnit

class SseStreamTest {
    private val server = MockWebServer()
    private lateinit var client: ApiClient

    @Before
    fun start() {
        server.start()
        client = ApiClient(server.url("/api/"), OkHttpClient())
    }

    @After
    fun stop() = server.shutdown()

    private fun events() = client.events("events") { LiveChatRefused(it) }

    @Test
    fun leavingCutsTheConnectionWithoutWaitingForTheNextEvent() = runBlocking {
        val hello = "event: hello\ndata: {}\n\n"
        server.enqueue(MockResponse().setBody(hello + ": later\n\n").throttleBody(hello.length.toLong(), 20, TimeUnit.SECONDS))
        val heard = CompletableDeferred<SseEvent>()
        val listening = launch(Dispatchers.Default) { events().collect(heard::complete) }
        assertEquals("hello", withTimeout(5_000) { heard.await() }.name)
        withTimeout(2_000) { listening.cancelAndJoin() }
    }

    @Test
    fun theFlowEndsWithTheAnswer() = runBlocking {
        server.enqueue(MockResponse().setBody("data: one\n\ndata: two\n\n"))
        assertEquals(listOf("one", "two"), events().toList().map { it.data })
    }

    @Test
    fun aRefusalKeepsItsReason() {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "7"))
        val refused = assertThrows(LiveChatRefused::class.java) { runBlocking { events().toList() } }
        assertEquals(429 to 7L, refused.status to refused.retryAfterSeconds)
    }
}
