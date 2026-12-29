package video.typetype.tv.data.api

import kotlinx.coroutines.flow.Flow
import video.typetype.tv.data.dto.RemoteTvStateDto
import video.typetype.tv.data.net.ApiClient
import video.typetype.tv.data.net.ApiJson
import java.io.IOException

class RemoteControlRefused(val status: Int) : IOException("Remote control refused with $status")

class RemoteControlApi(private val client: ApiClient) {
    fun commands(deviceId: String, name: String, standby: Boolean): Flow<SseEvent> {
        val query = mapOf("deviceId" to deviceId, "name" to name, "standby" to "true".takeIf { standby })
        return client.events("remote/tv/commands", query) { RemoteControlRefused(it.code) }
    }

    suspend fun publish(state: RemoteTvStateDto) {
        client.send("POST", "remote/tv/state", ApiJson.instance.encodeToString(RemoteTvStateDto.serializer(), state))
    }
}
