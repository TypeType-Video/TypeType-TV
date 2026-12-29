package video.typetype.tv.remote

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import video.typetype.tv.data.RemoteCommand
import video.typetype.tv.data.RemoteKey
import video.typetype.tv.data.RemoteScreen
import video.typetype.tv.data.RemoteTvState
import video.typetype.tv.data.device.RemoteIdentity
import video.typetype.tv.data.remote.RemoteLine

// Keeps the line to the phones and browsers of the account. On screen, the app answers. Closed, the line stays only
// when this TV may be started from another screen, and all it does is bring the app back.
class RemoteStation(
    private val lines: Flow<RemoteLine?>,
    private val identity: RemoteIdentity,
    private val standby: StateFlow<Boolean>,
    private val time: TimeSource = TimeSource.Monotonic,
    private val bringUp: () -> Unit,
) {
    private class Order(val command: RemoteCommand, val at: TimeMark)

    private val onScreen = MutableStateFlow(false)
    private val waiting = Channel<Order>(MAX_ORDERS, BufferOverflow.DROP_OLDEST)

    @Volatile
    private var line: RemoteLine? = null

    @Volatile
    private var startedAt: TimeMark? = null

    // An order the app never came up for must not play a video hours later.
    val orders: Flow<RemoteCommand> = waiting.receiveAsFlow()
        .onEach { startedAt = null }
        .filter { it.at.elapsedNow() < ORDER_LIFE }
        .map { it.command }

    // The app is opening for someone who is waiting for a video: no intro, and no question about who watches.
    val starting: Boolean get() = startedAt?.let { it.elapsedNow() < ORDER_LIFE } == true

    val visible: Boolean get() = onScreen.value

    fun shown(visible: Boolean) {
        onScreen.value = visible
    }

    suspend fun publish(state: RemoteTvState) {
        line?.publish(identity.deviceId, state)
    }

    suspend fun run() {
        combine(lines, onScreen, standby) { line, visible, closed -> line.takeIf { visible || closed } }
            .distinctUntilChanged()
            .collectLatest { hold(it) }
    }

    private suspend fun hold(next: RemoteLine?) {
        line = next
        if (next == null) return
        identity.link = next.status
        coroutineScope {
            launch {
                onScreen.collectLatest { visible ->
                    if (visible) return@collectLatest
                    // After the last thing the app itself said.
                    delay(LAST_WORD)
                    next.publish(identity.deviceId, closed())
                }
            }
            next.commands(identity.deviceId, { !onScreen.value }) { identity.name.value }.collect(::receive)
        }
    }

    private fun receive(command: RemoteCommand) {
        when {
            onScreen.value -> waiting.trySend(Order(command, time.markNow()))
            command is RemoteCommand.Rename -> identity.rename(command.name)
            command.startsApp() -> {
                while (waiting.tryReceive().isSuccess) Unit
                startedAt = time.markNow()
                waiting.trySend(Order(command, time.markNow()))
                bringUp()
            }
        }
    }

    private fun closed() = RemoteTvState(identity.name.value, RemoteScreen.Standby)

    private companion object {
        const val MAX_ORDERS = 32
        val ORDER_LIFE = 60.seconds
        val LAST_WORD = 300.milliseconds
    }
}

private fun RemoteCommand.startsApp(): Boolean = when (this) {
    is RemoteCommand.Open, is RemoteCommand.Queue, RemoteCommand.Wake -> true
    is RemoteCommand.Press -> key == RemoteKey.Home
    else -> false
}
