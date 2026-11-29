package video.typetype.tv.ui.remote

import android.app.Activity
import android.view.KeyEvent
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlin.math.abs
import kotlinx.coroutines.delay
import video.typetype.tv.data.RemoteCommand
import video.typetype.tv.data.RemoteKey
import video.typetype.tv.data.RemoteScreen
import video.typetype.tv.data.RemoteTvState
import video.typetype.tv.data.device.RemoteIdentity
import video.typetype.tv.data.remote.RemoteControlLink

private const val STATE_CHECK_MILLIS = 500L
private const val STATE_REFRESH_MILLIS = 5_000L
private const val PLAYING_REFRESH_MILLIS = 2_000L
private const val JUMP_MILLIS = 1_500L

// Keeps this TV reachable from the phones of the account: it applies their commands and tells them what shows. Keys
// are replayed into the activity as if they came from the remote in the hand, so focus and Back behave as usual.
@Composable
fun RemoteControlHost(
    link: RemoteControlLink,
    identity: RemoteIdentity,
    routes: RemoteRoutes,
    playback: RemotePlaybackSlot,
    screensaverShowing: Boolean,
    onWake: () -> Unit,
) {
    val activity = LocalActivity.current
    val showing by rememberUpdatedState(screensaverShowing)
    val wake by rememberUpdatedState(onWake)
    LaunchedEffect(link, identity) {
        link.commands(identity.deviceId) { identity.name.value }.collect { command ->
            when (command) {
                RemoteCommand.Play -> playback.current?.play()
                RemoteCommand.Pause -> playback.current?.pause()
                RemoteCommand.Wake -> wake()
                is RemoteCommand.Seek -> playback.current?.seekTo(command.positionMs)
                is RemoteCommand.Skip -> playback.current?.skip(command.deltaMs)
                is RemoteCommand.Open -> routes.open(command.url)
                is RemoteCommand.Press -> if (command.key == RemoteKey.Home) routes.home() else activity?.press(command.key)
                is RemoteCommand.Type -> routes.search(command.text)
                is RemoteCommand.Rename -> identity.rename(command.name)
            }
        }
    }
    LaunchedEffect(link, identity) {
        var last: RemoteTvState? = null
        var sentAt = 0L
        while (true) {
            val now = System.currentTimeMillis()
            val player = playback.current
            val state = RemoteTvState(
                name = identity.name.value,
                screen = if (showing) RemoteScreen.Screensaver else routes.screen,
                video = player?.video,
                positionMs = player?.positionMs ?: 0L,
                durationMs = player?.durationMs ?: 0L,
                playing = player?.playing ?: false,
            )
            // A seek or a skip is a change too: the position is not where the last state let the phone expect it.
            val expected = last?.let { it.positionMs + if (it.playing) now - sentAt else 0L } ?: 0L
            val jumped = abs(state.positionMs - expected) > JUMP_MILLIS
            val changed = jumped || state.copy(positionMs = 0) != last?.copy(positionMs = 0)
            val due = now - sentAt >= if (state.playing) PLAYING_REFRESH_MILLIS else STATE_REFRESH_MILLIS
            if (changed || due) {
                link.publish(identity.deviceId, state)
                last = state
                sentAt = now
            }
            delay(STATE_CHECK_MILLIS)
        }
    }
}

private fun Activity.press(key: RemoteKey) {
    val code = when (key) {
        RemoteKey.Up -> KeyEvent.KEYCODE_DPAD_UP
        RemoteKey.Down -> KeyEvent.KEYCODE_DPAD_DOWN
        RemoteKey.Left -> KeyEvent.KEYCODE_DPAD_LEFT
        RemoteKey.Right -> KeyEvent.KEYCODE_DPAD_RIGHT
        RemoteKey.Ok -> KeyEvent.KEYCODE_DPAD_CENTER
        RemoteKey.Back -> KeyEvent.KEYCODE_BACK
        RemoteKey.Home -> return
    }
    dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
}
