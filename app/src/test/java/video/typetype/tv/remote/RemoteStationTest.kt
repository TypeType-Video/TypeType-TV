package video.typetype.tv.remote

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.RemoteCommand
import video.typetype.tv.data.RemoteKey
import video.typetype.tv.data.RemoteLinkStatus
import video.typetype.tv.data.RemoteScreen
import video.typetype.tv.data.RemoteTvState
import video.typetype.tv.data.device.DeviceStore
import video.typetype.tv.data.device.RemoteIdentity
import video.typetype.tv.data.remote.RemoteLine

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteStationTest {
    private class FakeLine : RemoteLine {
        override val status = MutableStateFlow(RemoteLinkStatus.Connected)
        val incoming = Channel<RemoteCommand>(Channel.UNLIMITED)
        val published = mutableListOf<RemoteTvState>()
        val openedInStandby = mutableListOf<Boolean>()
        var held = false

        override fun commands(deviceId: String, standby: () -> Boolean, name: () -> String): Flow<RemoteCommand> =
            incoming.receiveAsFlow()
                .onStart {
                    held = true
                    openedInStandby += standby()
                }
                .onCompletion { held = false }

        override suspend fun publish(deviceId: String, state: RemoteTvState) {
            published += state
        }
    }

    private class MemoryStore : DeviceStore {
        private val values = mutableMapOf<String, String>()
        override fun flag(key: String, fallback: Boolean) = values[key]?.toBoolean() ?: fallback
        override fun putFlag(key: String, value: Boolean) = values.set(key, value.toString())
        override fun text(key: String, fallback: String) = values[key] ?: fallback
        override fun putText(key: String, value: String) = values.set(key, value)
    }

    private val line = FakeLine()
    private val standby = MutableStateFlow(true)
    private val video = RemoteCommand.Open("https://www.youtube.com/watch?v=x", 42_000)
    private var opened = 0

    private fun TestScope.station(): RemoteStation {
        val station = RemoteStation(MutableStateFlow(line), RemoteIdentity(MemoryStore()) { "Salon" }, standby, testScheduler.timeSource) { opened++ }
        backgroundScope.launch { station.run() }
        runCurrent()
        return station
    }

    @Test
    fun aVideoSentToAClosedTvOpensTheAppAndWaitsForIt() = runTest {
        val station = station()
        assertEquals(listOf(true), line.openedInStandby)
        line.incoming.send(video)
        runCurrent()
        assertEquals(1, opened)
        assertTrue(station.starting)
        station.shown(true)
        assertEquals(video, station.orders.first())
        assertFalse(station.starting)
        assertTrue(line.held)
    }

    @Test
    fun onScreenTheAppAnswersWithoutBeingOpenedAgain() = runTest {
        val station = station()
        station.shown(true)
        runCurrent()
        line.incoming.send(RemoteCommand.Press(RemoteKey.Down))
        assertEquals(RemoteCommand.Press(RemoteKey.Down), station.orders.first())
        assertEquals(0, opened)
    }

    @Test
    fun aClosedTvIgnoresWhatDoesNotOpenIt() = runTest {
        val station = station()
        listOf(RemoteCommand.Pause, RemoteCommand.Press(RemoteKey.Down), RemoteCommand.Type("lofi")).forEach { line.incoming.send(it) }
        runCurrent()
        assertEquals(0, opened)
        assertFalse(station.starting)
        assertNull(withTimeoutOrNull(1.seconds) { station.orders.first() })
    }

    @Test
    fun anOrderTheAppNeverCameUpForIsForgotten() = runTest {
        val station = station()
        line.incoming.send(video)
        runCurrent()
        testScheduler.advanceTimeBy(61.seconds)
        assertFalse(station.starting)
        assertNull(withTimeoutOrNull(1.seconds) { station.orders.first() })
    }

    @Test
    fun leavingTheAppTellsThePhonesItIsClosed() = runTest {
        val station = station()
        station.shown(true)
        runCurrent()
        line.published.clear()
        station.shown(false)
        testScheduler.advanceTimeBy(1.seconds)
        assertEquals(listOf(RemoteTvState("Salon", RemoteScreen.Standby)), line.published)
        assertTrue(line.held)
    }

    @Test
    fun withoutTheSettingTheLineIsOnlyHeldOnScreen() = runTest {
        standby.value = false
        val station = station()
        assertFalse(line.held)
        station.shown(true)
        runCurrent()
        assertTrue(line.held)
        station.shown(false)
        runCurrent()
        assertFalse(line.held)
    }
}
