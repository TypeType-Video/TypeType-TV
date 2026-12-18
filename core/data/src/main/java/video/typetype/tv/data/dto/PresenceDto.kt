package video.typetype.tv.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class DevicePresenceRequest(
    val clientName: String,
    val clientVersion: String,
    val deviceId: String,
    val deviceName: String,
    val deviceType: String,
)

@Serializable
data class PlaybackPresenceRequest(
    val clientName: String,
    val clientVersion: String,
    val deviceId: String,
    val deviceName: String,
    val deviceType: String,
    val videoUrl: String,
    val title: String,
    val thumbnail: String? = null,
    val channelName: String? = null,
    val channelUrl: String? = null,
    val positionMs: Long,
    val durationMs: Long? = null,
    val isLive: Boolean? = null,
    val playbackSpeed: Float? = null,
    val paused: Boolean,
)
