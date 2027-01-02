package video.typetype.tv.ui

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import video.typetype.tv.ui.util.RemoteActivity

// The keys that work the same on every screen; [paging] is off where the screen has its own use for them.
@Composable
internal fun Modifier.appKeys(remote: RemoteActivity, paging: Boolean, onVoiceSearch: () -> Unit): Modifier {
    val focusManager = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        val code = event.nativeKeyEvent.keyCode
        val pressed = event.type == KeyEventType.KeyDown
        if (pressed) remote.keyPressed(SystemClock.uptimeMillis())
        when {
            // The remote's search or microphone key, from any screen: the search opens listening.
            code == KeyEvent.KEYCODE_SEARCH -> {
                if (pressed && event.nativeKeyEvent.repeatCount == 0) onVoiceSearch()
                true
            }
            code in PAGE_KEYS && paging -> {
                if (pressed) {
                    val direction = if (code in PAGE_DOWN_KEYS) FocusDirection.Down else FocusDirection.Up
                    repeat(PAGE_STEPS) { focusManager.moveFocus(direction) }
                }
                true
            }
            else -> false
        }
    }
}
