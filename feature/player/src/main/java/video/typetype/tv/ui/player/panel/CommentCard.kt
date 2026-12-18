package video.typetype.tv.ui.player.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import coil3.compose.AsyncImage
import coil3.decode.BitmapFactoryDecoder
import coil3.request.ImageRequest
import video.typetype.tv.data.Comment
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.Glyph
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.detail.CommentTranslations
import video.typetype.tv.ui.detail.TranslationState
import video.typetype.tv.ui.detail.commentDescription
import video.typetype.tv.ui.detail.commentLikesLabel
import video.typetype.tv.ui.detail.commentRepliesLabel
import video.typetype.tv.ui.detail.translationLabel
import video.typetype.tv.ui.util.commentAge
import java.util.Locale

private const val BODY_LINES = 8
private const val REPLY_BODY_LINES = 6

@Composable
internal fun CommentCard(
    comment: Comment,
    translations: CommentTranslations?,
    repliesOpen: Boolean,
    modifier: Modifier,
    reply: Boolean,
    onClick: () -> Unit,
) {
    val canOpen = !reply && comment.repliesPage != null
    val translation = translations?.takeIf { comment.text.any(Char::isLetter) }?.stateOf(comment)
    val text = (translation as? TranslationState.Translated)?.text ?: comment.text
    val hint = translation?.let { translationLabel(it) }
    val language = interfaceLanguage()
    ReadingRow(
        spoken = commentDescription(comment, repliesAvailable = canOpen && !repliesOpen, text, hint),
        modifier = modifier,
        onClick = if (canOpen) onClick else ({}),
        onLongClick = if (translation == null) null else ({ translations.toggle(comment, language) }),
    ) { focused ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(if (reply) 26.dp else 32.dp).clip(CircleShape).background(Palette.SurfaceRaised),
                contentAlignment = Alignment.Center,
            ) {
                TextLabel(comment.author.take(1).uppercase(), Type.Label, maxLines = 1)
                comment.avatarUrl?.let { url ->
                    val context = LocalContext.current
                    val still = remember(url) { ImageRequest.Builder(context).data(url).decoderFactory(BitmapFactoryDecoder.Factory()).build() }
                    AsyncImage(still, null, Modifier.size(if (reply) 26.dp else 32.dp), contentScale = ContentScale.Crop)
                }
            }
            TextLabel(comment.author, Type.Title, Modifier.weight(1f, fill = false), maxLines = 1)
            commentAge(comment).takeIf { it.isNotBlank() }?.let { TextLabel(it, Type.Meta, maxLines = 1) }
            Spacer(Modifier.weight(1f))
            if (comment.pinned) Glyph(Icons.Rounded.PushPin, Palette.AccentSoft, 18)
            if (comment.hearted) Glyph(Icons.Rounded.Favorite, Palette.Accent, 18)
        }
        Spacer(Modifier.height(6.dp))
        TextLabel(text, Type.Body.copy(color = Palette.TextHigh), maxLines = if (reply) REPLY_BODY_LINES else BODY_LINES)
        val footer = listOfNotNull(commentLikesLabel(comment), commentRepliesLabel(comment).takeIf { !reply })
        if (footer.isNotEmpty() || hint != null) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                footer.forEach { TextLabel(it, Type.Meta, maxLines = 1) }
                if (canOpen) {
                    Glyph(
                        if (repliesOpen) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        Palette.AccentSoft,
                        18,
                    )
                }
                if (hint != null) {
                    // Kept in the layout while hidden, so the card does not grow under the focus.
                    val shown = focused || translation != TranslationState.Original
                    TextLabel(hint, Type.Meta, Modifier.alpha(if (shown) 1f else 0f), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun interfaceLanguage(): String {
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.ENGLISH
    return remember(locale) { Locale.Builder().setLocale(locale).clearExtensions().build().toLanguageTag() }
}
