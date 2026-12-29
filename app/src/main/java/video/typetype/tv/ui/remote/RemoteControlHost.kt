package video.typetype.tv.ui.remote

import android.app.Activity
import android.media.AudioManager
import android.view.KeyEvent
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import video.typetype.tv.data.RemoteCommand
import video.typetype.tv.data.RemoteKey
import video.typetype.tv.data.RemoteScreen
import video.typetype.tv.data.RemoteTvState
import video.typetype.tv.data.device.RemoteIdentity
import video.typetype.tv.remote.RemoteStation

private const val STATE_CHECK_MILLIS = 500L
private const val STATE_REFRESH_MILLIS = 5_000L
private const val PLAYING_REFRESH_MILLIS = 2_000L
private const val JUMP_MILLIS = 1_500L

@Composable
fun RemoteControlHost(
    station: RemoteStation,
    identity: RemoteIdentity,
    routes: RemoteRoutes,
    playback: RemotePlaybackSlot,
    screensaverShowing: Boolean,
    followShortLink: suspend (String) -> String?,
    onWake: () -> Unit,
) {
    val activity = LocalActivity.current
    val showing by rememberUpdatedState(screensaverShowing)
    val wake by rememberUpdatedState(onWake)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(station, routes, lifecycle) {
        // Only on screen: an order the app never came up for must not play when someone opens it much later.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { routes.ready }.first { it }
            station.orders.collect { command ->
                when (command) {
                    RemoteCommand.Play -> playback.current?.play()
                    RemoteCommand.Pause -> playback.current?.pause()
                    RemoteCommand.Wake -> wake()
                    is RemoteCommand.Seek -> playback.current?.seekTo(command.positionMs)
                    is RemoteCommand.Skip -> playback.current?.skip(command.deltaMs)
                    is RemoteCommand.Open -> {
                        wake()
                        routes.open(command.url, command.positionMs, playback.current)
                    }
                    is RemoteCommand.Press -> when (command.key) {
                        RemoteKey.Home -> routes.home()
                        RemoteKey.VolumeUp -> activity?.adjustVolume(AudioManager.ADJUST_RAISE)
                        RemoteKey.VolumeDown -> activity?.adjustVolume(AudioManager.ADJUST_LOWER)
                        RemoteKey.Mute -> activity?.adjustVolume(AudioManager.ADJUST_TOGGLE_MUTE)
                        else -> activity?.press(command.key)
                    }
                    is RemoteCommand.Type -> routes.receive(command.text, followShortLink)
                    is RemoteCommand.Rename -> identity.rename(command.name)
                    is RemoteCommand.Queue -> routes.enqueue(command.video, command.next)
                }
            }
        }
    }
    LaunchedEffect(station, identity, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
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
                val expected = last?.let { it.positionMs + if (it.playing) now - sentAt else 0L } ?: 0L
                val jumped = abs(state.positionMs - expected) > JUMP_MILLIS
                val changed = jumped || state.copy(positionMs = 0) != last?.copy(positionMs = 0)
                val due = now - sentAt >= if (state.playing) PLAYING_REFRESH_MILLIS else STATE_REFRESH_MILLIS
                if (changed || due) {
                    station.publish(state)
                    last = state
                    sentAt = now
                }
                delay(STATE_CHECK_MILLIS)
            }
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
        RemoteKey.Home, RemoteKey.VolumeUp, RemoteKey.VolumeDown, RemoteKey.Mute -> return
    }
    dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
}

private fun Activity.adjustVolume(direction: Int) {
    val audio = getSystemService(AudioManager::class.java) ?: return
    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
}
