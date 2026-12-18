package video.typetype.tv.ui.player

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.TextLabel

// What to tell a viewer who has been waiting since [key] changed: nothing during the first seconds, which most
// repairs fit in, then why, then that it is slower than usual.
@Composable
internal fun rememberRepairMessage(repairing: Boolean, waiting: Boolean, key: Any?): Int? {
    var message by remember(key, waiting) { mutableStateOf<Int?>(null) }
    LaunchedEffect(key, waiting) {
        if (!waiting) return@LaunchedEffect
        delay(QUIET_MILLIS)
        message = R.string.player_youtube_repairing
        delay(LONG_WAIT_MILLIS - QUIET_MILLIS)
        message = R.string.player_youtube_repairing_long
    }
    return message.takeIf { repairing }
}

// Sits under the spinner at the centre of the picture, so the spinner never moves when it appears.
@Composable
internal fun YoutubeRepairLine(@StringRes message: Int?, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = message,
        transitionSpec = { fadeIn(tween(FADE_MILLIS)) togetherWith fadeOut(tween(FADE_MILLIS)) },
        contentAlignment = Alignment.Center,
        modifier = modifier.offset(y = BELOW_SPINNER),
        label = "youtube-repair",
    ) { shown ->
        if (shown != null) {
            Box(
                Modifier
                    .background(Palette.Scrim, RoundedCornerShape(10.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                TextLabel(
                    stringResource(shown),
                    Type.Title.copy(textAlign = TextAlign.Center),
                    Modifier.widthIn(max = 640.dp),
                    maxLines = 2,
                )
            }
        }
    }
}

private const val QUIET_MILLIS = 3_000L
private const val LONG_WAIT_MILLIS = 60_000L
private const val FADE_MILLIS = 400
private val BELOW_SPINNER = 60.dp
