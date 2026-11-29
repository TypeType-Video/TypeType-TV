package video.typetype.tv.ui.screensaver

import android.text.format.DateFormat
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.ConfigurationCompat
import kotlinx.coroutines.delay
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.ui.components.TextLabel
import java.text.SimpleDateFormat
import java.util.Date

private val POSES = listOf(
    R.drawable.screensaver_pose_1,
    R.drawable.screensaver_pose_2,
    R.drawable.screensaver_pose_3,
    R.drawable.screensaver_pose_4,
)
private val CORNERS = listOf(Alignment.BottomEnd, Alignment.BottomStart, Alignment.TopEnd, Alignment.TopStart)
private val ClockDrift = 14.dp
private const val DRIFT_STEP_MILLIS = 100L
private const val POSE_MILLIS = 60_000L
private const val BLOCK_WIDTH = 0.46f
private const val BLOCK_HEIGHT = 0.3f
private const val POSE_HEIGHT = 0.2f
private val Glow = Color(0xFF2A1416)

private val TimeStyle = TextStyle(fontWeight = FontWeight.Light, fontSize = 132.sp, lineHeight = 140.sp, color = Palette.TextHigh)
private val DateStyle = TextStyle(fontWeight = FontWeight.Normal, fontSize = 30.sp, lineHeight = 38.sp, color = Palette.TextMid)

// The time and date in large type with a faint warm glow behind them, and Tyme in a corner. The block drifts slowly and
// Tyme changes pose and corner every minute, so nothing stays lit in one place; the drift moves in a few steps a second
// because each step redraws the whole screen on boxes that cannot redraw only what moved.
@Composable
internal fun ClockScreensaver() {
    val now = rememberMinute()
    var pose by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(POSE_MILLIS)
            pose = (pose + 1) % POSES.size
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val freeWidth = with(density) { (maxWidth * (1 - BLOCK_WIDTH)).roundToPx() }
        val freeHeight = with(density) { (maxHeight * (1 - BLOCK_HEIGHT)).roundToPx() }
        val speed = with(density) { ClockDrift.toPx() }
        var position by remember { mutableStateOf(IntOffset.Zero) }
        LaunchedEffect(freeWidth, freeHeight, speed) {
            val start = withFrameMillis { it }
            while (true) {
                val (x, y) = Drift.position(withFrameMillis { it } - start, freeWidth, freeHeight, speed)
                position = IntOffset(x, y)
                delay(DRIFT_STEP_MILLIS)
            }
        }
        val blockWidth = with(density) { (maxWidth * BLOCK_WIDTH).toPx() }
        val blockHeight = with(density) { (maxHeight * BLOCK_HEIGHT).toPx() }
        Box(
            Modifier.fillMaxSize().drawBehind {
                val center = Offset(position.x + blockWidth / 2, position.y + blockHeight / 2)
                drawRect(Brush.radialGradient(listOf(Glow, Color.Black), center, radius = size.minDimension * 0.75f))
            },
        )
        Column(Modifier.offset { position }.padding(start = 24.dp)) {
            TextLabel(timeText(now), TimeStyle, maxLines = 1)
            TextLabel(dateText(now), DateStyle, maxLines = 1)
        }
        val poseHeight = maxHeight * POSE_HEIGHT
        Crossfade(targetState = pose, animationSpec = tween(1_200), label = "screensaver-pose") { shown ->
            Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = CORNERS[shown % CORNERS.size]) {
                Image(
                    painter = painterResource(POSES[shown]),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(poseHeight),
                )
            }
        }
    }
}

@Composable
private fun rememberMinute(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MINUTE_MILLIS - System.currentTimeMillis() % MINUTE_MILLIS)
            now = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
private fun timeText(now: Long): String = DateFormat.getTimeFormat(LocalContext.current).format(Date(now))

@Composable
private fun dateText(now: Long): String {
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: return ""
    val pattern = DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
    return SimpleDateFormat(pattern, locale).format(Date(now)).replaceFirstChar { it.titlecase(locale) }
}

private const val MINUTE_MILLIS = 60_000L
