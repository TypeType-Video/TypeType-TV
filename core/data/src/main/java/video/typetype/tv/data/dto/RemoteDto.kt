package video.typetype.tv.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class RemoteCommandDto(
    val kind: String = "",
    val positionMs: Long? = null,
    val skipMs: Long? = null,
    val url: String? = null,
    val key: String? = null,
    val text: String? = null,
    val name: String? = null,
    val video: RemoteQueuedVideoDto? = null,
)

@Serializable
data class RemoteQueuedVideoDto(
    val url: String = "",
    val title: String = "",
    val channel: String = "",
    val thumbnail: String = "",
    val durationSeconds: Int = 0,
)

@Serializable
data class RemoteVideoDto(val url: String, val title: String, val channel: String, val thumbnail: String)

@Serializable
data class RemoteTvStateDto(
    val deviceId: String,
    val name: String,
    val screen: String,
    val video: RemoteVideoDto? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val playing: Boolean = false,
)
