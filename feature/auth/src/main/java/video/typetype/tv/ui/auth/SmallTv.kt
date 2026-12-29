package video.typetype.tv.ui.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import video.typetype.tv.theme.Palette
import video.typetype.tv.ui.util.LocalPerformance

// The television of the logo with a picture on its screen, switched on for the person the remote is on.
@Composable
internal fun SmallTv(lit: Boolean, modifier: Modifier = Modifier, screen: @Composable BoxScope.() -> Unit) {
    val smooth = LocalPerformance.current.smoothAnimations
    val line by animateColorAsState(
        targetValue = if (lit) Palette.Accent else Palette.Outline,
        animationSpec = if (smooth) tween(160) else snap(),
        label = "small-tv",
    )
    val opening = remember { Animatable(1f) }
    LaunchedEffect(lit) {
        // A television the remote only passes over is left while it opens: its picture must not stay closed.
        if (!lit || !smooth) {
            opening.snapTo(1f)
            return@LaunchedEffect
        }
        opening.snapTo(CLOSED)
        opening.animateTo(1f, tween(OPENING_MS, easing = FastOutSlowInEasing))
    }
    Box(modifier.size(SMALL_TV_WIDTH, SMALL_TV_HEIGHT).drawBehind { drawCabinet(line) }) {
        Box(
            Modifier
                .offset(SCREEN_X, SCREEN_Y)
                .size(SCREEN_WIDTH, SCREEN_HEIGHT)
                .clip(SCREEN_SHAPE)
                .background(SCREEN_OFF)
                .graphicsLayer { scaleY = opening.value },
            contentAlignment = Alignment.Center,
            content = screen,
        )
    }
}

private fun DrawScope.drawCabinet(line: Color) {
    val stroke = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val antenna = Path().apply {
        moveTo(54.dp.toPx(), 4.dp.toPx())
        lineTo(80.dp.toPx(), 28.dp.toPx())
        lineTo(106.dp.toPx(), 4.dp.toPx())
    }
    drawPath(antenna, line, style = stroke)
    drawRoundRect(
        line,
        topLeft = Offset(3.dp.toPx(), 29.dp.toPx()),
        size = Size(154.dp.toPx(), 104.dp.toPx()),
        cornerRadius = CornerRadius(13.dp.toPx()),
        style = stroke,
    )
    drawLine(line, Offset(123.dp.toPx(), 30.dp.toPx()), Offset(123.dp.toPx(), 132.dp.toPx()), stroke.width)
    drawCircle(line, 6.5.dp.toPx(), Offset(140.dp.toPx(), 62.dp.toPx()))
    drawCircle(line, 6.5.dp.toPx(), Offset(140.dp.toPx(), 91.dp.toPx()))
}

internal val SMALL_TV_WIDTH = 160.dp
internal val SMALL_TV_HEIGHT = 136.dp
private val SCREEN_X = 6.dp
private val SCREEN_Y = 32.dp
private val SCREEN_WIDTH = 114.dp
private val SCREEN_HEIGHT = 98.dp
private val SCREEN_SHAPE = RoundedCornerShape(topStart = 9.dp, topEnd = 3.dp, bottomEnd = 3.dp, bottomStart = 9.dp)
private val SCREEN_OFF = Color(0xFF101013)
internal val SCREEN_CENTER = Offset(63f / 160f, 81f / 136f)
private const val CLOSED = 0.02f
private const val OPENING_MS = 240
