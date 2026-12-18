package video.typetype.tv.data.net

import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class CancelledCallTest {
    @Test
    fun anAnswerNobodyWaitsForIsClosedOffTheCallersThread() {
        val answered = CountDownLatch(1)
        val closedOn = CompletableFuture<String>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            answered.countDown()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(ClosingBody(closedOn)).build()
        }.build()
        val client = ApiClient("http://localhost/".toHttpUrl(), http)
        Executors.newSingleThreadExecutor { Thread(it, CALLER) }.asCoroutineDispatcher().use { caller ->
            runBlocking {
                val call = launch(caller) { client.execute(Request.Builder().url(client.baseUrl).build()) }
                launch(caller) {
                    answered.await(5, TimeUnit.SECONDS)
                    Thread.sleep(200)
                    call.cancel()
                }
            }
        }
        assertFalse(closedOn.get(5, TimeUnit.SECONDS).startsWith(CALLER))
    }

    private class ClosingBody(private val closedOn: CompletableFuture<String>) : ResponseBody() {
        private val source = object : ForwardingSource(Buffer().writeUtf8("{}")) {
            override fun close() {
                closedOn.complete(Thread.currentThread().name)
                super.close()
            }
        }.buffer()

        override fun contentType(): MediaType? = null
        override fun contentLength(): Long = 2
        override fun source(): BufferedSource = source
    }

    private companion object {
        const val CALLER = "caller"
    }
}
