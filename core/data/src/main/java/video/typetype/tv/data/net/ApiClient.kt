package video.typetype.tv.data.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import javax.net.ssl.SSLException
import kotlin.coroutines.resumeWithException

class ApiClient(
    val baseUrl: HttpUrl,
    val http: OkHttpClient,
    val json: Json = ApiJson.instance,
    private val retry: RetryPolicy = RetryPolicy(),
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    fun url(path: String, query: Map<String, String?> = emptyMap()): HttpUrl {
        val builder = baseUrl.newBuilder()
        path.split('/').filter { it.isNotEmpty() }.forEach { builder.addPathSegment(it) }
        query.forEach { (name, value) -> if (value != null) builder.addQueryParameter(name, value) }
        return builder.build()
    }

    fun urlWithSegment(path: String, segment: String, query: Map<String, String?> = emptyMap()): HttpUrl {
        val builder = baseUrl.newBuilder()
        path.split('/').filter { it.isNotEmpty() }.forEach { builder.addPathSegment(it) }
        builder.addPathSegment(segment)
        query.forEach { (name, value) -> if (value != null) builder.addQueryParameter(name, value) }
        return builder.build()
    }

    suspend fun <T> get(
        path: String,
        strategy: DeserializationStrategy<T>,
        query: Map<String, String?> = emptyMap(),
        anonymous: Boolean = false,
    ): T = withRetry {
        checked(execute(jsonRequest("GET", url(path, query), null, anonymous))).decode(json, strategy)
    }

    suspend fun <T> post(
        path: String,
        body: String?,
        strategy: DeserializationStrategy<T>,
        query: Map<String, String?> = emptyMap(),
    ): T = checked(execute(jsonRequest("POST", url(path, query), body))).decode(json, strategy)

    suspend fun <T> postAllowing(
        path: String,
        body: String?,
        strategy: DeserializationStrategy<T>,
        accepted: Set<Int>,
        anonymous: Boolean = false,
    ): Pair<Int, T> {
        val raw = execute(jsonRequest("POST", url(path), body, anonymous))
        if (raw.status !in accepted) throw ApiException(failure(raw))
        return raw.status to raw.decode(json, strategy)
    }

    suspend fun send(method: String, path: String, body: String? = null): RawResponse =
        checked(execute(jsonRequest(method, url(path), body)))

    suspend fun send(method: String, url: HttpUrl, body: String?): RawResponse =
        checked(execute(jsonRequest(method, url, body)))

    private suspend fun <T> withRetry(block: suspend () -> T): T {
        var attempt = 1
        while (true) {
            try {
                return block()
            } catch (failure: ApiException) {
                if (attempt >= retry.maxAttempts || !retry.isRetryable(failure.failure)) throw failure
                pause(retry.delayMillis(attempt, failure.failure))
                attempt++
            }
        }
    }

    suspend fun execute(request: Request): RawResponse {
        val call = http.newCall(request)
        val response = try {
            call.await()
        } catch (failure: IOException) {
            throw ApiException(transportFailure(failure), failure)
        }
        return try {
            withContext(Dispatchers.IO) {
                RawResponse(
                    status = response.code,
                    body = try {
                        response.body.string()
                    } catch (failure: IOException) {
                        throw ApiException(transportFailure(failure), failure)
                    },
                    requestId = response.header(REQUEST_ID_HEADER),
                    retryAfterMillis = response.header("Retry-After")?.toLongOrNull()?.times(1_000L),
                )
            }
        } finally {
            response.close()
        }
    }

    private fun checked(raw: RawResponse): RawResponse {
        if (!raw.isSuccess) throw ApiException(failure(raw))
        return raw
    }

    // A video that needs a Google account points to the instance page that connects one.
    private fun failure(raw: RawResponse): ApiFailure {
        val failure = raw.toFailure(json)
        if (failure.code != "youtube_session_required") return failure
        return failure.copy(youtubeConnectUrl = instancePage(baseUrl, "youtube-session").toString())
    }

    private fun jsonRequest(method: String, url: HttpUrl, body: String?, anonymous: Boolean = false): Request {
        val requestBody: RequestBody? = when {
            body != null -> body.toRequestBody(JSON_TYPE)
            method == "GET" || method == "DELETE" -> null
            else -> "".toRequestBody(JSON_TYPE)
        }
        val request = Request.Builder().url(url).method(method, requestBody)
        if (anonymous) request.tag(Anonymous::class.java, Anonymous)
        return request.build()
    }

    companion object {
        const val REQUEST_ID_HEADER = "X-Request-Id"
        private val JSON_TYPE = "application/json".toMediaType()
    }
}

internal fun transportFailure(failure: IOException): ApiFailure {
    val category = if (failure is SSLException) FailureCategory.Tls else FailureCategory.Network
    return ApiFailure(category, null, null, failure.message ?: "Network error", null)
}

private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (continuation.isActive) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, _, _ -> response.close() }
        }
    })
}
