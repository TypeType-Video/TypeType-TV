package video.typetype.tv.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.Request
import video.typetype.tv.data.dto.RemoteTvStateDto
import video.typetype.tv.data.net.ApiClient
import video.typetype.tv.data.net.ApiJson
import java.io.IOException

class RemoteControlRefused(val status: Int) : IOException("Remote control refused with $status")

class RemoteControlApi(private val client: ApiClient) {
    // The stream the TV keeps open: the instance lists it to the phones of the account while it lives.
    fun commands(deviceId: String, name: String): Flow<SseEvent> = flow {
        val request = Request.Builder()
            .url(client.url("remote/tv/commands", mapOf("deviceId" to deviceId, "name" to name)))
            .header("Accept", "text/event-stream")
            .build()
        val call = client.http.newCall(request)
        val cancel = currentCoroutineContext()[Job]?.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw RemoteControlRefused(response.code)
                val reader = SseReader(response.body.source())
                while (true) emit(reader.next() ?: break)
            }
        } finally {
            cancel?.dispose()
        }
    }.flowOn(Dispatchers.IO)

    suspend fun publish(state: RemoteTvStateDto) {
        client.send("POST", "remote/tv/state", ApiJson.instance.encodeToString(RemoteTvStateDto.serializer(), state))
    }
}
