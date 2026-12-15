package video.typetype.tv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.data.Channel
import video.typetype.tv.data.Video
import video.typetype.tv.ui.player.AdvanceAtEndEffect
import video.typetype.tv.ui.player.PlayerSession
import video.typetype.tv.ui.player.PlayerUiState

class AdvanceAtEndEffectTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var player: ExoPlayer
    private lateinit var state: PlayerUiState
    private lateinit var session: PlayerSession
    private val opened = mutableListOf<String>()
    private var next by mutableStateOf<Video?>(null)

    @Before
    fun create() {
        rule.runOnUiThread {
            player = ExoPlayer.Builder(InstrumentationRegistry.getInstrumentation().targetContext).build()
            state = PlayerUiState()
            session = PlayerSession(player, state)
        }
    }

    @After
    fun release() {
        rule.runOnUiThread { player.release() }
    }

    private fun show(autoplay: Boolean = true, onOpen: (Video) -> Unit = {}) {
        rule.setContent {
            AdvanceAtEndEffect(state, session, next, autoAdvance = autoplay && next != null) {
                opened += it.id
                onOpen(it)
            }
        }
    }

    private fun end() {
        rule.runOnUiThread { state.isEnded = true }
        rule.waitForIdle()
    }

    @Test
    fun theEndOpensTheNextVideoOnceEvenWhenTheQueueMovesOn() {
        next = video("a")
        show { next = video("b") }
        end()
        assertEquals(listOf("a"), opened)
    }

    @Test
    fun aVideoQueuedAfterTheEndStarts() {
        show()
        end()
        assertEquals(emptyList<String>(), opened)
        rule.runOnUiThread { next = video("a") }
        rule.waitForIdle()
        assertEquals(listOf("a"), opened)
    }

    @Test
    fun withoutAutoplayTheEndStays() {
        next = video("a")
        show(autoplay = false)
        end()
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun replayingLetsTheNextEndAdvanceAgain() {
        next = video("a")
        show()
        end()
        rule.runOnUiThread { state.isEnded = false }
        rule.waitForIdle()
        end()
        assertEquals(listOf("a", "a"), opened)
    }

    private fun video(id: String) = Video(id, id, Channel("", "Channel", "", ""), 60, genre = "", description = "")
}
