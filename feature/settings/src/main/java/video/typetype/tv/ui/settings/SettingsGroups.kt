package video.typetype.tv.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.FocusSurface
import video.typetype.tv.ui.components.Glyph
import video.typetype.tv.ui.components.TextLabel

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun GroupPanel(
    group: SettingsGroup,
    session: SettingsSession,
    onAction: (String) -> Unit,
    onChange: (SettingChange) -> Unit,
    onChoose: (ChoiceRequest) -> Unit,
    onEdit: (TextRequest) -> Unit,
    onRead: (GuideRequest) -> Unit,
    onAsk: (PermissionRequest) -> Unit,
) {
    // Coming from the rail lands on the first row while it is in view, not on the row level with the group's name.
    val list = rememberLazyListState()
    val firstRow = remember(group.id) { FocusRequester() }
    Column(Modifier.fillMaxSize()) {
        TextLabel(stringResource(group.titleRes).uppercase(), Type.Label)
        Spacer(Modifier.height(14.dp))
        LazyColumn(
            state = list,
            modifier = Modifier.focusProperties {
                enter = { if (list.firstVisibleItemIndex == 0) firstRow else FocusRequester.Default }
            },
            contentPadding = PaddingValues(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(group.items, key = { _, item -> item.id }) { index, item ->
                Box(if (index == 0) Modifier.focusRequester(firstRow) else Modifier) {
                    SettingRow(item, session, onAction, onChange, onChoose, onEdit, onRead, onAsk)
                }
            }
        }
    }
}

@Composable
internal fun GroupItem(
    group: SettingsGroup,
    selected: Boolean,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(
        onClick = onFocused,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Tab
                this.selected = selected
            },
        shape = Shapes.Panel,
        focusedScale = 1.03f,
        onFocused = onFocused,
    ) { focused ->
        val container = animateColorAsState(
            targetValue = when {
                focused -> Palette.TextHigh
                selected -> Palette.Glass
                else -> Palette.Surface.copy(alpha = 0f)
            },
            animationSpec = tween(160),
            label = "group-container",
        )
        val content = animateColorAsState(
            targetValue = when {
                focused -> Palette.Ink
                selected -> Palette.TextHigh
                else -> Palette.TextMid
            },
            animationSpec = tween(160),
            label = "group-content",
        )
        val bar = animateDpAsState(if (selected && !focused) 18.dp else 0.dp, tween(200), label = "group-bar")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(container.value)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(3.dp).height(bar.value).background(Palette.Accent, Shapes.Chip))
            Glyph(group.icon(), content.value, 20)
            TextLabel(stringResource(group.titleRes), Type.Button.copy(color = content.value), maxLines = 1)
        }
    }
}
