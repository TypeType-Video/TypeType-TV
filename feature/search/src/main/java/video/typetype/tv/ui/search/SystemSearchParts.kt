package video.typetype.tv.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.SearchKind
import video.typetype.tv.data.VideoService
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Dimens
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.FocusSurface
import video.typetype.tv.ui.components.Glyph
import video.typetype.tv.ui.components.ServiceMark
import video.typetype.tv.ui.components.displayName
import video.typetype.tv.ui.util.focusEntersAt

private val WordShape = RoundedCornerShape(12.dp)

/** The services as logos inside the search bar; the chosen one is lit, OK on another searches there. */
@Composable
internal fun ServicePicker(sources: List<VideoService>, current: VideoService, onSelect: (VideoService) -> Unit) {
    // Past a few services the capsule keeps its width: the next logo peeks at its edge and scrolls in with the focus.
    val start = sources.indexOf(current).coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (start - SHOWN_SERVICES + 1).coerceAtLeast(0))
    val width = if (sources.size > SHOWN_SERVICES) Modifier.width(PickerSlot * (SHOWN_SERVICES + 0.5f)) else Modifier
    LazyRow(
        state = state,
        modifier = Modifier.clip(Shapes.Button).background(Palette.Ink).then(width),
        contentPadding = PaddingValues(5.dp),
        horizontalArrangement = Arrangement.spacedBy(PickerGap),
    ) {
        items(sources, key = { it.serviceId }) { source ->
            val chosen = source == current
            val description = stringResource(R.string.search_source, source.displayName())
            FocusSurface(
                onClick = { onSelect(source) },
                modifier = Modifier.size(PickerMark).semantics {
                    role = Role.RadioButton
                    selected = chosen
                    contentDescription = description
                },
                shape = CircleShape,
                focusedScale = 1.08f,
            ) { focused ->
                val back = when {
                    focused -> Palette.TextHigh
                    chosen -> Palette.SurfaceRaised
                    else -> Palette.Ink
                }
                Box(Modifier.size(PickerMark).background(back), contentAlignment = Alignment.Center) {
                    ServiceMark(source, 22, active = chosen || focused)
                }
            }
        }
    }
}

private const val SHOWN_SERVICES = 3
private val PickerMark = 42.dp
private val PickerGap = 6.dp
private val PickerSlot = PickerMark + PickerGap

/** The kinds of result as plain words: the open one is bright, the focused one sits on white. */
@Composable
internal fun PlainKindTabs(source: VideoService, kind: SearchKind, onSelect: (SearchKind) -> Unit, openTab: FocusRequester) {
    val kinds = SearchKind.available(source)
    if (kinds.size < 2) return
    Row(Modifier.focusEntersAt(openTab), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        kinds.forEach { tab ->
            val open = tab == kind
            FocusSurface(
                onClick = { onSelect(tab) },
                modifier = (if (open) Modifier.focusRequester(openTab) else Modifier).semantics {
                    role = Role.Tab
                    selected = open
                },
                shape = Shapes.Button,
                focusedScale = Dimens.FocusScaleSmall,
            ) { focused ->
                val color = when {
                    focused -> Palette.Ink
                    open -> Palette.TextHigh
                    else -> Palette.TextLow
                }
                BasicText(
                    text = stringResource(tab.labelRes),
                    style = Type.Button.copy(color = color),
                    modifier = Modifier
                        .background(if (focused) Palette.TextHigh else Color.Transparent)
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
    }
}

/** One line of words that scrolls from left to right: the last searches, or the suggestions for the query. */
@Composable
internal fun WordRow(
    words: List<String>,
    icon: ImageVector,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    entry: FocusRequester? = null,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(end = Dimens.SafeEnd),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(words, key = { _, word -> word }) { index, word ->
            FocusSurface(
                onClick = { onPick(word) },
                modifier = (if (index == 0 && entry != null) Modifier.focusRequester(entry) else Modifier)
                    .semantics {
                        role = Role.Button
                        contentDescription = word
                    },
                shape = WordShape,
                focusedScale = Dimens.FocusScaleSmall,
            ) { focused ->
                Row(
                    Modifier
                        .background(if (focused) Palette.TextHigh else Color.Transparent)
                        .height(52.dp)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Glyph(icon, if (focused) Palette.Ink else Palette.TextLow, 20)
                    BasicText(word, style = Type.Key.copy(color = if (focused) Palette.Ink else Palette.TextHigh), maxLines = 1)
                }
            }
        }
    }
}
