package video.typetype.tv.data.remote

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import video.typetype.tv.data.RemoteCommand
import video.typetype.tv.data.RemoteKey
import video.typetype.tv.data.RemoteLinkStatus
import video.typetype.tv.data.RemoteScreen
import video.typetype.tv.data.RemoteTvState
import video.typetype.tv.data.RemoteVideo
import video.typetype.tv.data.api.RemoteControlApi
import video.typetype.tv.data.net.ApiClient
import video.typetype.tv.data.net.RetryPolicy

class RemoteControlLinkTest {
    private lateinit var server: MockWebServer
    private val pauses = mutableListOf<Long>()
    private lateinit var link: RemoteControlLink

    @Before
    fun start() {
        server = MockWebServer().also { it.start() }
        val client = ApiClient(server.url("/api/"), OkHttpClient(), retry = RetryPolicy.NONE)
        link = RemoteControlLink(RemoteControlApi(client)) { pauses += it }
    }

    @After
    fun stop() {
        server.shutdown()
    }

    private fun stream(body: String) = MockResponse().setHeader("Content-Type", "text/event-stream").setBody(body)

    private fun command(json: String) = "event: command\ndata: $json\n\n"

    @Test
    fun commandsArriveAndADroppedStreamReconnects() = runBlocking {
        server.enqueue(stream("event: hello\ndata: {}\n\n" + command("""{"kind":"key","key":"down"}""")))
        server.enqueue(stream("event: hello\ndata: {}\n\n" + command("""{"kind":"skip","skipMs":-10000}""")))
        val commands = link.commands("tv-1234567890", { false }) { "Salon" }.take(2).toList()
        assertEquals(listOf(RemoteCommand.Press(RemoteKey.Down), RemoteCommand.Skip(-10_000)), commands)
        assertEquals(listOf(1_000L), pauses)
        val first = server.takeRequest().requestUrl
        assertEquals("tv-1234567890", first?.queryParameter("deviceId"))
        assertEquals("Salon", first?.queryParameter("name"))
    }

    @Test
    fun aRefusalWaitsTheLongestStep() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(409))
        server.enqueue(stream(command("""{"kind":"play"}""")))
        assertEquals(listOf(RemoteCommand.Play), link.commands("tv-1234567890", { false }) { "Salon" }.take(1).toList())
        assertEquals(listOf(60_000L), pauses)
    }

    @Test
    fun theStatusSaysWhetherTheServerHasTheRemote() = runBlocking {
        assertEquals(RemoteLinkStatus.Off, link.status.value)
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(409))
        server.enqueue(stream("event: hello\ndata: {}\n\n" + command("""{"kind":"play"}""")))
        val seen = mutableListOf<RemoteLinkStatus>()
        link = RemoteControlLink(RemoteControlApi(ApiClient(server.url("/api/"), OkHttpClient(), retry = RetryPolicy.NONE))) {
            seen += link.status.value
        }
        link.commands("tv-1234567890", { false }) { "Salon" }.take(1).collect { seen += link.status.value }
        assertEquals(listOf(RemoteLinkStatus.Unsupported, RemoteLinkStatus.Refused, RemoteLinkStatus.Connected), seen)
        assertEquals(RemoteLinkStatus.Off, link.status.value)
    }

    @Test
    fun onlyKnownCommandsAreKept() {
        assertEquals(RemoteCommand.Seek(42_000), RemoteControlLink.decode("""{"kind":"seek","positionMs":42000}"""))
        assertEquals(RemoteCommand.Open("https://www.youtube.com/watch?v=x"), RemoteControlLink.decode("""{"kind":"open","url":"https://www.youtube.com/watch?v=x"}"""))
        assertEquals(
            RemoteCommand.Open("https://www.youtube.com/watch?v=x", 150_000),
            RemoteControlLink.decode("""{"kind":"open","url":"https://www.youtube.com/watch?v=x","positionMs":150000}"""),
        )
        assertEquals(
            RemoteCommand.Open("https://www.youtube.com/watch?v=x"),
            RemoteControlLink.decode("""{"kind":"open","url":"https://www.youtube.com/watch?v=x","positionMs":-1}"""),
        )
        assertEquals(RemoteCommand.Type("lofi"), RemoteControlLink.decode("""{"kind":"text","text":"lofi"}"""))
        assertEquals(RemoteCommand.Rename("Chambre"), RemoteControlLink.decode("""{"kind":"rename","name":" Chambre "}"""))
        assertEquals(RemoteCommand.Wake, RemoteControlLink.decode("""{"kind":"wake"}"""))
        assertEquals(RemoteCommand.Press(RemoteKey.VolumeUp), RemoteControlLink.decode("""{"kind":"key","key":"volume_up"}"""))
        assertEquals(RemoteCommand.Press(RemoteKey.Mute), RemoteControlLink.decode("""{"kind":"key","key":"mute"}"""))
        assertNull(RemoteControlLink.decode("""{"kind":"key","key":"power"}"""))
        assertNull(RemoteControlLink.decode("""{"kind":"open","url":"javascript:alert(1)"}"""))
        assertNull(RemoteControlLink.decode("""{"kind":"seek"}"""))
        assertNull(RemoteControlLink.decode("""{"kind":"reboot"}"""))
        assertNull(RemoteControlLink.decode("not json"))
        assertNull(RemoteControlLink.decode("""{"kind":"queue","url":"https://www.youtube.com/watch?v=x"}"""))
        assertNull(RemoteControlLink.decode("""{"kind":"queue","video":{"url":"javascript:alert(1)"}}"""))
    }

    @Test
    fun aQueuedVideoCarriesWhatTheCardShows() {
        val queued = RemoteControlLink.decode(
            """{"kind":"queue_next","video":{"url":"https://www.youtube.com/watch?v=x","title":"Long video","channel":"Someone",""" +
                """"thumbnail":"https://i.ytimg.com/vi/x/hq.jpg","durationSeconds":5400}}""",
        ) as RemoteCommand.Queue
        assertEquals(true, queued.next)
        assertEquals("https://www.youtube.com/watch?v=x", queued.video.id)
        assertEquals("Long video", queued.video.title)
        assertEquals("Someone", queued.video.channel.name)
        assertEquals(5400, queued.video.durationSeconds)
        assertEquals("https://i.ytimg.com/vi/x/hq.jpg", queued.video.thumbnailUrl)
        val last = RemoteControlLink.decode("""{"kind":"queue","video":{"url":"https://www.nicovideo.jp/watch/sm9","thumbnail":""}}""")
        assertEquals(false, (last as RemoteCommand.Queue).next)
        assertNull(last.video.thumbnailUrl)
    }

    @Test
    fun theStateGoesOutWithTheDeviceId() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204))
        val state = RemoteTvState(
            name = "Salon",
            screen = RemoteScreen.Player,
            video = RemoteVideo("https://www.youtube.com/watch?v=x", "A video", "A channel", null),
            positionMs = 5_000,
            durationMs = 60_000,
            playing = true,
        )
        link.publish("tv-1234567890", state)
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"deviceId\":\"tv-1234567890\"") && body.contains("\"screen\":\"player\""))
        assertTrue(body, body.contains("\"positionMs\":5000") && body.contains("\"title\":\"A video\""))
    }

    @Test
    fun aStateTheServerRefusesIsDropped() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("{\"error\":\"REMOTE_TV_OFFLINE\"}"))
        link.publish("tv-1234567890", RemoteTvState(name = "Salon", screen = RemoteScreen.Home))
        assertEquals(1, server.requestCount)
    }
}
