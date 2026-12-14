package video.typetype.tv.ui.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.SubscriptionGroup
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.FocusSurface
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.components.TvOverlay
import video.typetype.tv.ui.util.requestFocusWhenReady

@Composable
internal fun SubscriptionGroupPicker(
    groups: List<SubscriptionGroup>,
    selectedGroup: SubscriptionGroup?,
    ungrouped: Boolean,
    onDismiss: () -> Unit,
    onSelect: (SubscriptionGroup?, Boolean) -> Unit,
) {
    val selectedIndex = when {
        ungrouped -> 1
        selectedGroup != null -> groups.indexOfFirst { it.id == selectedGroup.id }.let { if (it < 0) 0 else it + 2 }
        else -> 0
    }
    val labels = listOf(
        stringResource(R.string.subscriptions_all_feeds),
        stringResource(R.string.subscriptions_ungrouped),
    ) + groups.map { it.name }
    TvOverlay(onDismiss) {
        val selectedRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { selectedRequester.requestFocusWhenReady() }
        Column(
            Modifier.width(420.dp).clip(Shapes.Panel).background(Palette.Surface).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextLabel(stringResource(R.string.subscriptions_choose_feed_title), Type.Headline)
            LazyColumn(
                state = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex),
                modifier = Modifier.heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(labels) { index, label ->
                    val isSelected = index == selectedIndex
                    FocusSurface(
                        onClick = { onSelect(groups.getOrNull(index - 2), index == 1) },
                        modifier = Modifier.fillMaxWidth()
                            .then(if (isSelected) Modifier.focusRequester(selectedRequester) else Modifier)
                            .semantics { selected = isSelected },
                        shape = Shapes.Chip,
                        focusedScale = 1f,
                    ) { focused ->
                        TextLabel(
                            label,
                            Type.Body.copy(color = if (focused || isSelected) Palette.TextHigh else Palette.TextMid),
                            modifier = Modifier.fillMaxWidth()
                                .background(if (focused || isSelected) Palette.SurfaceRaised else Palette.Surface)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}
