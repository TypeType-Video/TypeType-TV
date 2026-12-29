package video.typetype.tv.data.session

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import video.typetype.tv.data.dto.InstanceDto
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiJson
import video.typetype.tv.data.net.InMemorySecretStore

class AccountSwitchTest {
    private lateinit var server: MockWebServer
    private val store = InMemorySecretStore()
    private val refused = mutableSetOf<String>()

    @Before
    fun start() {
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.path.orEmpty().substringAfter("/api/").substringBefore('?')
                    val person = request.getHeader("Authorization")?.removePrefix("Bearer ")
                    return when {
                        path == "auth/refresh" -> MockResponse().setResponseCode(401)
                        path != "auth/me" -> MockResponse().setResponseCode(404)
                        person == null || person in refused -> MockResponse().setResponseCode(401)
                        else -> MockResponse().setBody("""{"id":"$person","publicUsername":"$person"}""")
                    }
                }
            }
            start()
        }
        store.put("api_base", server.url("/api/").toString())
        store.put("instance", ApiJson.instance.encodeToString(InstanceDto.serializer(), InstanceDto(name = "Test")))
        store.put("access_token", "lea")
        store.put("profile", """{"id":"lea","publicUsername":"lea"}""")
    }

    @After
    fun stop() {
        server.shutdown()
    }

    private fun SessionManager.person() = (state.value as SessionState.SignedIn).profile.id

    private fun SessionManager.people() = accounts.all.value.map { it.id }

    private fun SessionManager.slotOf(id: String) = accounts.all.value.first { it.id == id }.slot

    private suspend fun SessionManager.add(id: String) {
        startAccountChoice()
        startAdding()
        signInWithDevice(id)
    }

    private suspend fun shared(askAtLaunch: Boolean = true) = SessionManager(store) { askAtLaunch }.apply {
        restore()
        add("tom")
    }

    @Test
    fun theSessionOfAnOlderVersionIsTheFirstPerson() = runBlocking {
        val session = SessionManager(store)
        session.restore()
        assertEquals("lea", session.person())
        assertEquals(listOf("lea"), session.people())
    }

    @Test
    fun addingSomeoneKeepsTheOthersSignedIn() = runBlocking {
        val session = shared()
        assertEquals("tom", session.person())
        assertEquals(listOf("lea", "tom"), session.people())
        assertEquals("lea", store.get("access_token"))

        session.startAccountChoice()
        session.chooseAccount(session.slotOf("lea"))
        assertEquals("lea", session.person())
    }

    @Test
    fun aSharedTvAsksWhoWatchesAtLaunch() = runBlocking {
        shared()
        val session = SessionManager(store)
        session.restore()
        assertNull((session.state.value as SessionState.Choosing).previous)
        session.chooseAccount(session.slotOf("lea"))
        assertEquals("lea", session.person())
    }

    @Test
    fun withoutTheQuestionTheLastPersonIsBack() = runBlocking {
        shared()
        val session = SessionManager(store) { false }
        session.restore()
        assertEquals("tom", session.person())
    }

    @Test
    fun aRequestStillRunningAfterASwitchStaysWithItsOwnAccount() = runBlocking {
        val session = SessionManager(store)
        session.restore()
        val before = (session.state.value as SessionState.SignedIn).backend
        session.add("tom")
        assertEquals("lea", before.api.me().id)

        refused += "lea"
        assertThrows(ApiException::class.java) { runBlocking { before.api.me() } }
        assertEquals("tom", session.person())
        assertNull(store.get("access_token"))
        assertEquals("tom", (session.state.value as SessionState.SignedIn).backend.api.me().id)
    }

    @Test
    fun someoneWhoseSessionEndedIsStillThereAndSignsInAgain() = runBlocking {
        shared()
        refused += "lea"
        val session = SessionManager(store)
        session.restore()
        session.chooseAccount(session.slotOf("lea"))
        assertEquals(SignOutReason.Expired, (session.state.value as SessionState.SignedOut).notice)
        assertEquals(listOf("lea", "tom"), session.people())

        refused.clear()
        session.signInWithDevice("lea")
        assertEquals("lea", session.person())
        assertEquals(listOf("lea", "tom"), session.people())
    }

    @Test
    fun removingOnePersonOffersTheOthers() = runBlocking {
        val session = shared()
        session.signOut()
        assertEquals(listOf("lea"), session.people())
        assertNull((session.state.value as SessionState.Choosing).previous)
        session.chooseAccount(session.slotOf("lea"))
        session.signOut()
        assertTrue(session.state.value is SessionState.SignedOut)
        assertNull(store.get("access_token"))
    }

    @Test
    fun addingTheSamePersonTwiceKeepsOneEntry() = runBlocking {
        val session = shared()
        session.add("lea")
        assertEquals("lea", session.person())
        assertEquals(listOf("tom", "lea"), session.people())
        assertNull(store.get("access_token"))
    }

    @Test
    fun givingUpReturnsToTheSameApp() = runBlocking {
        val session = SessionManager(store)
        session.restore()
        val signedIn = session.state.value
        session.startAccountChoice()
        val choosing = session.state.value
        session.startAdding()
        assertSame(signedIn, session.state.value.app())
        session.cancelAdding()
        assertSame(choosing, session.state.value)
        session.cancelAccountChoice()
        assertSame(signedIn, session.state.value)
    }

    @Test
    fun someoneRefusedWhileBeingAddedLeavesNothing() = runBlocking {
        val session = SessionManager(store)
        session.restore()
        refused += "tom"
        assertThrows(ApiException::class.java) { runBlocking { session.add("tom") } }
        assertEquals(listOf("lea"), session.people())
        session.cancelAdding()
        session.cancelAccountChoice()
        assertEquals("lea", session.person())
    }

    @Test
    fun leavingTheServerForgetsEveryone() = runBlocking {
        val session = shared()
        val other = session.slotOf("tom")
        session.changeInstance()
        assertEquals(emptyList<String>(), session.people())
        assertNull(store.get("access_token"))
        assertNull(store.get("$other.access_token"))
        assertEquals(SessionState.Unconfigured, session.state.value)
    }
}
