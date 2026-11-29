package video.typetype.tv.data.remote

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerializationException
import video.typetype.tv.data.RemoteCommand
import video.typetype.tv.data.RemoteKey
import video.typetype.tv.data.RemoteTvState
import video.typetype.tv.data.api.RemoteControlApi
import video.typetype.tv.data.api.RemoteControlRefused
import video.typetype.tv.data.dto.RemoteCommandDto
import video.typetype.tv.data.dto.RemoteTvStateDto
import video.typetype.tv.data.dto.RemoteVideoDto
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiJson
import java.io.IOException

// The TV's side of the phone remote: the command stream stays open while it is collected and comes back after a drop
// with backoff; a refusal (another account's limit of TVs, an old server without the remote) waits the longest step.
class RemoteControlLink(
    private val api: RemoteControlApi,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    fun commands(deviceId: String, name: () -> String): Flow<RemoteCommand> = flow {
        var failures = 0
        while (true) {
            try {
                api.commands(deviceId, name()).collect { event ->
                    when (event.name) {
                        HELLO -> failures = 0
                        COMMAND -> decode(event.data)?.let { emit(it) }
                    }
                }
            } catch (_: RemoteControlRefused) {
                failures = BACKOFF_MILLIS.lastIndex
            } catch (_: IOException) {
                // A dropped stream: reconnect below.
            }
            pause(BACKOFF_MILLIS[failures.coerceAtMost(BACKOFF_MILLIS.lastIndex)])
            failures++
        }
    }

    suspend fun publish(deviceId: String, state: RemoteTvState) {
        try {
            api.publish(state.toDto(deviceId))
        } catch (_: ApiException) {
            // The stream is not open yet or the server dropped it: the next state goes out after the reconnection.
        }
    }

    companion object {
        private const val HELLO = "hello"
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
                "open" -> dto.url?.takeIf { it.startsWith("http") }?.let(RemoteCommand::Open)
                "key" -> RemoteKey.entries.firstOrNull { it.wire == dto.key }?.let(RemoteCommand::Press)
                "text" -> dto.text?.let(RemoteCommand::Type)
                "rename" -> dto.name?.trim()?.takeIf(String::isNotEmpty)?.let(RemoteCommand::Rename)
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
