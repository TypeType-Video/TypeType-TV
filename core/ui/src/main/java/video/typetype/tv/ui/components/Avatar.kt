package video.typetype.tv.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.decode.BitmapFactoryDecoder
import coil3.gif.repeatCount
import coil3.request.ImageRequest
import coil3.request.crossfade
import video.typetype.tv.data.AccountBadge
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Type

@Composable
internal fun Avatar(account: AccountBadge, animated: Boolean, modifier: Modifier = Modifier) {
    val description = account.name?.let { stringResource(R.string.profile_description, it) }
        ?: stringResource(R.string.profile_description_anonymous)
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Palette.AccentDeep)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        var loaded by remember(account.imageUrl) { mutableStateOf(false) }
        if (!loaded) BasicText(account.initials, style = Type.Label.copy(color = Palette.AccentSoft))
        account.imageUrl?.let { url ->
            val context = LocalContext.current
            val request = remember(url, animated) { avatarRequest(context, url, animated) }
            AsyncImage(
                model = request,
                contentDescription = null,
                onSuccess = { loaded = true },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// The animated and still versions are cached under their own keys; each shows the other while it loads, so
// switching between them, or coming back to a tab, never flashes the initials.
private fun avatarRequest(context: Context, url: String, animated: Boolean): ImageRequest {
    val animatedKey = "avatar-animated-$url"
    val stillKey = "avatar-still-$url"
    val builder = ImageRequest.Builder(context).data(url).crossfade(false)
    return if (animated || isEmojiPicture(url)) {
        builder.repeatCount(AVATAR_REPEAT_FOREVER).memoryCacheKey(animatedKey).placeholderMemoryCacheKey(stillKey).build()
    } else {
        builder.decoderFactory(BitmapFactoryDecoder.Factory()).memoryCacheKey(stillKey).placeholderMemoryCacheKey(animatedKey).build()
    }
}

private const val AVATAR_REPEAT_FOREVER = -1
private const val SVG = ".svg"

fun isEmojiPicture(url: String): Boolean = url.endsWith(SVG)
