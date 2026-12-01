package video.typetype.tv.ui.components

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.decode.BitmapFactoryDecoder
import coil3.gif.repeatCount
import coil3.request.ImageRequest
import coil3.request.crossfade
import video.typetype.tv.resources.R
import video.typetype.tv.ui.brand.BrandLogo
import video.typetype.tv.data.AccountBadge
import video.typetype.tv.navigation.TopTab
import video.typetype.tv.theme.Dimens
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.util.LocalPerformance
import video.typetype.tv.ui.util.LocalRemoteActivity

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TopNav(
    selected: TopTab?,
    onSelect: (TopTab) -> Unit,
    account: AccountBadge,
    modifier: Modifier = Modifier,
    contentEntry: FocusRequester? = null,
    // What Down reaches from the right end of the bar, when the screen has something under the profile picture.
    cornerEntry: FocusRequester? = null,
    navEntry: FocusRequester? = null,
    onNavFocusChange: (Boolean) -> Unit = {},
    updateVersion: String? = null,
    onUpdate: () -> Unit = {},
    hidden: Set<TopTab> = emptySet(),
) {
    TopNavLayout(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val fade = TOP_NAV_FADE.toPx()
                val solid = Palette.Ink.copy(alpha = TOP_NAV_SCRIM_ALPHA)
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to solid,
                            size.height / (size.height + fade) to solid,
                            1f to Color.Transparent,
                        ),
                        endY = size.height + fade,
                    ),
                    size = Size(size.width, size.height + fade),
                )
            }
            .padding(start = Dimens.SafeStart, end = Dimens.SafeEnd, top = Dimens.SafeTop)
            .height(Dimens.TopNavHeight),
        logo = { BrandLogo() },
        mark = { BrandLogo(wordmark = false) },
    ) {
        val ownEntry = remember { FocusRequester() }
        val selectedRequester = navEntry ?: ownEntry
        Row(
            modifier = Modifier
                .focusProperties {
                    enter = { selectedRequester }
                    // Left from the first tab stays on it instead of dropping into the screen below.
                    exit = { if (it == FocusDirection.Left) FocusRequester.Cancel else FocusRequester.Default }
                }
                .focusGroup()
                .onFocusChanged { onNavFocusChange(it.hasFocus) },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tabs = TopTab.entries.filterNot { it in hidden }
            tabs.forEach { tab ->
                val downTo = if (tab == tabs.last() && updateVersion == null) cornerEntry ?: contentEntry else contentEntry
                NavTab(
                    tab = tab,
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    modifier = (if (tab == selected) Modifier.focusRequester(selectedRequester) else Modifier)
                        .focusProperties { downTo?.let { down = it } },
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A round button: with the Live tab, a labelled pill left no room for the last tab of the bar.
            if (updateVersion != null) {
                CircleButton(
                    icon = Icons.Rounded.SystemUpdate,
                    description = stringResource(R.string.update_pill_description, updateVersion),
                    onClick = onUpdate,
                    modifier = Modifier.focusProperties { (cornerEntry ?: contentEntry)?.let { down = it } },
                    diameter = 40,
                    emphasized = true,
                )
            }
            Avatar(account, animated = LocalPerformance.current.animatedAvatar && LocalRemoteActivity.current.idle)
        }
    }
}

// The tabs between the logo and the trailing buttons, centred in the room left. When the full logo leaves too little
// room, as the longer French labels do, only its mark stays, so the tabs never run under the logo or the profile.
@Composable
private fun TopNavLayout(
    modifier: Modifier,
    logo: @Composable () -> Unit,
    mark: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Layout(contents = listOf(logo, mark, content), modifier = modifier) { (logoPart, markPart, bar), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val full = logoPart.first().measure(loose)
        val compact = markPart.first().measure(loose)
        val tabs = bar[0].measure(loose.copy(maxWidth = Constraints.Infinity))
        val trailing = bar[1].measure(loose)
        val width = constraints.maxWidth
        val gap = TOP_NAV_GAP.roundToPx()
        val brand = if (full.width + tabs.width + trailing.width + 2 * gap <= width) full else compact
        val room = width - brand.width - trailing.width
        val height = constraints.maxHeight
        layout(width, height) {
            brand.place(0, (height - brand.height) / 2)
            tabs.place(brand.width + (room - tabs.width) / 2, (height - tabs.height) / 2)
            trailing.place(width - trailing.width, (height - trailing.height) / 2)
        }
    }
}

@Composable
private fun NavTab(
    tab: TopTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val container by animateColorAsState(
        targetValue = when {
            focused -> Palette.TextHigh
            selected -> Palette.Glass
            else -> androidx.compose.ui.graphics.Color.Transparent
        },
        animationSpec = tween(160),
        label = "tab-container",
    )
    val content by animateColorAsState(
        targetValue = when {
            focused -> Palette.Ink
            selected -> Palette.TextHigh
            else -> Palette.TextMid
        },
        animationSpec = tween(160),
        label = "tab-content",
    )
    val label = stringResource(tab.labelRes)
    FocusSurface(
        onClick = onClick,
        modifier = modifier.semantics {
            role = Role.Tab
            this.selected = selected
            contentDescription = label
        },
        shape = Shapes.Button,
        focusedScale = Dimens.FocusScaleSmall,
        interactionSource = source,
    ) {
        Row(
            modifier = Modifier
                .background(container)
                .padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(tab.icon, content, 18)
            BasicText(label, style = Type.Button.copy(color = content), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun Avatar(account: AccountBadge, animated: Boolean, modifier: Modifier = Modifier) {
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
        BasicText(account.initials, style = Type.Label.copy(color = Palette.AccentSoft))
        account.imageUrl?.let { url ->
            val context = LocalContext.current
            val request = remember(url, animated) { avatarRequest(context, url, animated) }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private val TOP_NAV_FADE = 28.dp
private val TOP_NAV_GAP = 16.dp
private const val TOP_NAV_SCRIM_ALPHA = 0.94f

// The animated and still versions are cached under their own keys; each shows the other while it loads, so
// switching between them, or coming back to a tab, never flashes the initials.
private fun avatarRequest(context: Context, url: String, animated: Boolean): ImageRequest {
    val animatedKey = "avatar-animated-$url"
    val stillKey = "avatar-still-$url"
    val builder = ImageRequest.Builder(context).data(url).crossfade(false)
    return if (animated) {
        builder.repeatCount(AVATAR_REPEAT_FOREVER).memoryCacheKey(animatedKey).placeholderMemoryCacheKey(stillKey).build()
    } else {
        builder.decoderFactory(BitmapFactoryDecoder.Factory()).memoryCacheKey(stillKey).placeholderMemoryCacheKey(animatedKey).build()
    }
}
private const val AVATAR_REPEAT_FOREVER = -1
