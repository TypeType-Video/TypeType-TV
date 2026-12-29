package video.typetype.tv.data.session

import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import video.typetype.tv.data.net.InMemorySecretStore
import video.typetype.tv.data.net.tls.PinTrust

class SessionRenewalPauseTest {
    private val server = MockWebServer()
    private val time = TestTimeSource()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.shutdown()

    private fun credentials() = AccountCredentials(
        slot = "",
        store = InMemorySecretStore(),
        pinTrust = PinTrust(),
        apiBase = server.url("/api/"),
        onRejected = { error("signed out") },
        time = time,
    ).apply { store("token-1") }

    @Test
    fun anOutageIsAskedAboutOnceThenAgainAfterThePause() {
        val credentials = credentials()
        server.enqueue(MockResponse().setResponseCode(502))
        repeat(4) { assertThrows(IOException::class.java) { credentials.refreshBlocking("token-1") } }
        assertEquals(1, server.requestCount)

        time += 5.seconds
        server.enqueue(MockResponse().setBody("""{"accessToken":"token-2"}"""))
        assertEquals("token-2", credentials.refreshBlocking("token-1"))
        assertEquals("token-2", credentials.refreshBlocking("token-1"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun aRenewedSessionCanBeRenewedAgainAtOnce() {
        val credentials = credentials()
        server.enqueue(MockResponse().setBody("""{"accessToken":"token-2"}"""))
        server.enqueue(MockResponse().setBody("""{"accessToken":"token-3"}"""))
        assertEquals("token-2", credentials.refreshBlocking("token-1"))
        assertEquals("token-3", credentials.refreshBlocking("token-2"))
    }
}
