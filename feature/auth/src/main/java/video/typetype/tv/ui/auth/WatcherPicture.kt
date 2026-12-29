package video.typetype.tv.ui.auth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import video.typetype.tv.data.AccountInitials
import video.typetype.tv.data.session.KnownAccount
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.components.isEmojiPicture

@Composable
internal fun KnownAccount.displayName(): String =
    name?.takeUnless { guest } ?: stringResource(if (guest) R.string.settings_guest else R.string.who_watches_unnamed)

@Composable
internal fun WatcherPicture(account: KnownAccount, imageUrl: String?, lit: Boolean) {
    Box(
        Modifier.fillMaxSize().background(if (lit) Palette.AccentDeep else Palette.Surface).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        var loaded by remember(imageUrl) { mutableStateOf(false) }
        if (!loaded) {
            TextLabel(
                AccountInitials.of(account.name, account.guest),
                Type.Headline.copy(color = if (lit) Palette.AccentSoft else Palette.TextLow),
                maxLines = 1,
            )
        }
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                onSuccess = { loaded = true },
                contentScale = if (isEmojiPicture(imageUrl)) ContentScale.Fit else ContentScale.Crop,
                colorFilter = if (lit) null else SWITCHED_OFF,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun PlusMark(lit: Boolean) {
    val color = if (lit) Palette.TextHigh else Palette.TextLow
    Canvas(Modifier.size(38.dp)) {
        val width = 5.dp.toPx()
        drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), width, StrokeCap.Round)
        drawLine(color, Offset(center.x, 0f), Offset(center.x, size.height), width, StrokeCap.Round)
    }
}

private val SWITCHED_OFF = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(0f)
        timesAssign(ColorMatrix().apply { setToScale(DIMMED, DIMMED, DIMMED, 1f) })
    },
)
private const val DIMMED = 0.34f
