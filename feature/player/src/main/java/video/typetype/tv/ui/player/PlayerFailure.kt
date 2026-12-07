package video.typetype.tv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import video.typetype.tv.resources.R
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.MessageText
import video.typetype.tv.ui.util.UiMessage
import video.typetype.tv.ui.components.PillButton
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.util.requestFocusWhenReady

fun describePlaybackFailure(error: ApiException): UiMessage = when (error.failure.code) {
    TWITCH_OFFLINE -> UiMessage(R.string.player_twitch_ended)
    RESUME_REFUSED -> UiMessage(R.string.player_error_resume_refused, error.failure.requestId)
    else -> UiMessage(R.string.player_error_title, error.failure.requestId)
}

private const val TWITCH_OFFLINE = "twitch_offline"
private const val RESUME_REFUSED = "resume_refused"

@Composable
fun PlayerFailure(
    message: UiMessage?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onStartOver: (() -> Unit)? = null,
) {
    val retry = remember { FocusRequester() }
    val blocked = message?.link?.retry == false
    LaunchedEffect(blocked) { if (!blocked) retry.requestFocusWhenReady() }
    Box(modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TextLabel(stringResource(R.string.player_error_title), Type.Headline)
            MessageText(message?.takeIf { it.requestId != null || it.textRes != R.string.player_error_title })
            if (!blocked) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    label = stringResource(R.string.state_retry),
                    icon = Icons.Rounded.Replay,
                    onClick = onRetry,
                    emphasized = true,
                    modifier = Modifier.focusRequester(retry),
                )
                if (onStartOver != null) {
                    PillButton(
                        label = stringResource(R.string.detail_restart),
                        icon = Icons.Rounded.RestartAlt,
                        onClick = onStartOver,
                    )
                }
            }
        }
    }
}
