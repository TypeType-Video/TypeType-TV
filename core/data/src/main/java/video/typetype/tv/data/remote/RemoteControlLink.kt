package video.typetype.tv.data.remote

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.serialization.SerializationException
import video.typetype.tv.data.Channel
import video.typetype.tv.data.RemoteCommand
import video.typetype.tv.data.RemoteKey
import video.typetype.tv.data.RemoteLinkStatus
import video.typetype.tv.data.RemoteTvState
import video.typetype.tv.data.Video
import video.typetype.tv.data.api.RemoteControlApi
import video.typetype.tv.data.api.RemoteControlRefused
import video.typetype.tv.data.dto.RemoteCommandDto
import video.typetype.tv.data.dto.RemoteQueuedVideoDto
import video.typetype.tv.data.dto.RemoteTvStateDto
import video.typetype.tv.data.dto.RemoteVideoDto
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiJson
import java.io.IOException

// One account's line to its phones and browsers.
interface RemoteLine {
    val status: StateFlow<RemoteLinkStatus>

    fun commands(deviceId: String, standby: () -> Boolean, name: () -> String): Flow<RemoteCommand>

    suspend fun publish(deviceId: String, state: RemoteTvState)
}

class RemoteControlLink(
    private val api: RemoteControlApi,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) : RemoteLine {
    private val linkStatus = MutableStateFlow(RemoteLinkStatus.Off)
    override val status: StateFlow<RemoteLinkStatus> = linkStatus.asStateFlow()

    override fun commands(deviceId: String, standby: () -> Boolean, name: () -> String): Flow<RemoteCommand> = flow {
        var failures = 0
        while (true) {
            if (linkStatus.value == RemoteLinkStatus.Off) linkStatus.value = RemoteLinkStatus.Connecting
            try {
                api.commands(deviceId, name(), standby()).collect { event ->
                    when (event.name) {
                        HELLO -> {
                            failures = 0
                            linkStatus.value = RemoteLinkStatus.Connected
                        }
                        COMMAND -> decode(event.data)?.let { emit(it) }
                    }
                }
            } catch (refused: RemoteControlRefused) {
                failures = BACKOFF_MILLIS.lastIndex
                linkStatus.value = if (refused.status == NOT_FOUND) RemoteLinkStatus.Unsupported else RemoteLinkStatus.Refused
            } catch (_: IOException) {
                linkStatus.value = RemoteLinkStatus.Connecting
            }
            pause(BACKOFF_MILLIS[failures.coerceAtMost(BACKOFF_MILLIS.lastIndex)])
            failures++
        }
    }.onCompletion { linkStatus.value = RemoteLinkStatus.Off }

    override suspend fun publish(deviceId: String, state: RemoteTvState) {
        try {
            api.publish(state.toDto(deviceId))
        } catch (_: ApiException) {
        }
    }

    companion object {
        private const val HELLO = "hello"
        private const val NOT_FOUND = 404
        private const val COMMAND = "command"
        private val BACKOFF_MILLIS = longArrayOf(1_000L, 2_000L, 5_000L, 10_000L, 30_000L, 60_000L)

        fun decode(data: String): RemoteCommand? {
            val dto = try {
                ApiJson.instance.decodeFromString(RemoteCommandDto.serializer(), data)
            } catch (_: SerializationException) {
                return null
            } catch (_: IllegalArgumentException) {
                return null
            }
            return when (dto.kind) {
                "play" -> RemoteCommand.Play
                "pause" -> RemoteCommand.Pause
                "wake" -> RemoteCommand.Wake
                "seek" -> dto.positionMs?.takeIf { it >= 0 }?.let(RemoteCommand::Seek)
                "skip" -> dto.skipMs?.let(RemoteCommand::Skip)
                "open" -> dto.url?.takeIf { it.startsWith("http") }?.let { url -> RemoteCommand.Open(url, dto.positionMs?.takeIf { it >= 0 }) }
                "key" -> RemoteKey.entries.firstOrNull { it.wire == dto.key }?.let(RemoteCommand::Press)
                "text" -> dto.text?.let(RemoteCommand::Type)
                "rename" -> dto.name?.trim()?.takeIf(String::isNotEmpty)?.let(RemoteCommand::Rename)
                "queue", "queue_next" -> dto.video?.toVideo()?.let { RemoteCommand.Queue(it, next = dto.kind == "queue_next") }
                else -> null
            }
        }
    }
}

private fun RemoteTvState.toDto(deviceId: String) = RemoteTvStateDto(
    deviceId = deviceId,
    name = name,
    screen = screen.wire,
    video = video?.let { RemoteVideoDto(it.url, it.title, it.channel, it.thumbnailUrl.orEmpty()) },
    positionMs = positionMs,
    durationMs = durationMs,
    playing = playing,
)

private fun RemoteQueuedVideoDto.toVideo(): Video? = url.takeIf { it.startsWith("http") }?.let {
    Video(
        id = it,
        title = title,
        channel = Channel(id = "", name = channel, handle = "", subscribers = ""),
        durationSeconds = durationSeconds.coerceAtLeast(0),
        genre = "",
        description = "",
        thumbnailUrl = thumbnail.takeIf { thumb -> thumb.startsWith("http") },
    )
}
