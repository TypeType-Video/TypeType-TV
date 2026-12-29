package video.typetype.tv.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import video.typetype.tv.data.dto.InstanceDto
import video.typetype.tv.data.net.ApiJson
import video.typetype.tv.data.net.InMemorySecretStore
import video.typetype.tv.data.session.SessionManager
import video.typetype.tv.data.session.SessionState

class OpenQuestionTest {
    private val server = MockWebServer()
    private val store = InMemorySecretStore()
    private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
    private lateinit var session: SessionManager
    private lateinit var question: OpenQuestion

    @Before
    fun aSharedTvAsksWhoWatches() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val person = request.getHeader("Authorization")?.removePrefix("Bearer ")
                if (!request.path.orEmpty().endsWith("/auth/me")) return MockResponse().setResponseCode(404)
                return MockResponse().setBody("""{"id":"$person","publicUsername":"$person"}""")
            }
        }
        server.start()
        store.put("api_base", server.url("/api/").toString())
        store.put("instance", ApiJson.instance.encodeToString(InstanceDto.serializer(), InstanceDto(name = "Test")))
        store.put("access_token", "lea")
        store.put("profile", """{"id":"lea","publicUsername":"lea"}""")
        SessionManager(store).run {
            restore(ask = false)
            startAccountChoice()
            startAdding()
            signInWithDevice("tom")
        }
        session = SessionManager(store)
        session.restore(ask = true)
        question = OpenQuestion(session, scope)
    }

    @After
    fun stop() = server.shutdown()

    private suspend fun signedIn() = withTimeout(5_000) { session.state.first { it is SessionState.SignedIn } as SessionState.SignedIn }

    private suspend fun asked() = withTimeout(5_000) { session.state.first { it is SessionState.Choosing } as SessionState.Choosing }

    @Test
    fun closedTheTvAnswersForItsLastAccountAndAsksAgainOnceOpen() = runBlocking {
        question.leave()
        assertEquals("tom", signedIn().profile.id)
        question.comeBack(called = false)
        assertNull(asked().previous)
    }

    @Test
    fun aVideoSentToTheClosedTvIsNotStoppedByTheQuestion() = runBlocking {
        question.leave()
        signedIn()
        question.comeBack(called = true)
        assertEquals("tom", signedIn().profile.id)
    }

    @Test
    fun aVideoClosesTheChoiceOpenedOverTheApp() = runBlocking {
        session.chooseAccount(session.accounts.all.value.first { it.id == "lea" }.slot)
        session.startAccountChoice()
        question.leave()
        question.comeBack(called = true)
        assertEquals("lea", signedIn().profile.id)
    }

    @Test
    fun anAnsweredQuestionStaysAnswered() = runBlocking {
        session.chooseAccount(session.accounts.all.value.first { it.id == "lea" }.slot)
        question.leave()
        question.comeBack(called = false)
        assertEquals("lea", (session.state.value as SessionState.SignedIn).profile.id)
    }
}
