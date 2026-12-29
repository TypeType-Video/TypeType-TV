package video.typetype.tv.data.api

import kotlinx.coroutines.flow.Flow
import okhttp3.Response
import video.typetype.tv.data.net.ApiClient
import java.io.IOException

class LiveChatRefused(val status: Int, val retryAfterSeconds: Long?) : IOException("Live chat refused with $status") {
    constructor(response: Response) : this(response.code, response.header("Retry-After")?.toLongOrNull())
}

class LiveChatApi(private val client: ApiClient) {
    fun events(videoUrl: String): Flow<SseEvent> = client.events("live-chat", mapOf("url" to videoUrl), ::LiveChatRefused)
}
