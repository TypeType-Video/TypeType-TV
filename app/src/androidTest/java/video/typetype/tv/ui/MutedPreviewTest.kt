package video.typetype.tv.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.data.MockCatalog
import video.typetype.tv.playback.PlaybackProvider
import video.typetype.tv.playback.PlaybackRequest
import video.typetype.tv.playback.PlayerHandle
import video.typetype.tv.ui.player.MutedPreview

class MutedPreviewTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun previewResumesAfterSystemSettingsCoverTheActivity() {
        lateinit var player: ExoPlayer
        val playback = object : PlaybackProvider {
            override suspend fun open(context: Context, videoUrl: String, request: PlaybackRequest): PlayerHandle {
                player = ExoPlayer.Builder(context).build().apply { playWhenReady = true }
                return PlayerHandle(player)
            }
        }
        rule.setContent { MutedPreview(MockCatalog.lastReel, playback, onPlaying = {}) }
        rule.runOnIdle { assertTrue(player.playWhenReady) }
        val scenario = rule.activityRule.scenario
        scenario.moveToState(Lifecycle.State.STARTED)
        rule.runOnUiThread { assertFalse(player.playWhenReady) }
        scenario.moveToState(Lifecycle.State.CREATED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        rule.runOnIdle { assertTrue(player.playWhenReady) }
    }

    @Test
    fun previewReadyBehindSystemSettingsWaitsForTheReturn() {
        val answer = CompletableDeferred<Unit>()
        var player: ExoPlayer? = null
        val playback = object : PlaybackProvider {
            override suspend fun open(context: Context, videoUrl: String, request: PlaybackRequest): PlayerHandle {
                answer.await()
                return PlayerHandle(ExoPlayer.Builder(context).build().apply { playWhenReady = true }.also { player = it })
            }
        }
        rule.setContent { MutedPreview(MockCatalog.lastReel, playback, onPlaying = {}) }
        rule.waitForIdle()
        val scenario = rule.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        rule.runOnUiThread { answer.complete(Unit) }
        rule.waitUntil(5_000) { player != null }
        rule.runOnUiThread { assertFalse(player!!.playWhenReady) }
        scenario.moveToState(Lifecycle.State.RESUMED)
        rule.runOnIdle { assertTrue(player!!.playWhenReady) }
    }
}
