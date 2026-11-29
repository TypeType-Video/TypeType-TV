package video.typetype.tv.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Dimens
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.FocusSurface
import video.typetype.tv.ui.components.Glyph

@Composable
internal fun HomeRefreshButton(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val container by animateColorAsState(if (focused) Palette.TextHigh else Palette.Glass, tween(160), label = "refresh-button")
    val text by animateColorAsState(if (focused) Palette.Ink else Palette.TextHigh, tween(160), label = "refresh-text")
    val description = stringResource(R.string.home_refresh_description)
    val state = if (refreshing) stringResource(R.string.home_refreshing) else ""
    FocusSurface(
        onClick = { if (!refreshing) onRefresh() },
        modifier = modifier.semantics {
            role = Role.Button
            contentDescription = description
            stateDescription = state
        },
        shape = Shapes.Button,
        focusedScale = Dimens.FocusScaleSmall,
        interactionSource = interaction,
    ) {
        Row(
            modifier = Modifier
                .drawBehind { drawRect(container) }
                .defaultMinSize(minHeight = 40.dp)
                .padding(start = 12.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(Icons.Rounded.Refresh, { text }, 20)
            BasicText(stringResource(R.string.home_refresh), style = Type.Button, color = { text }, maxLines = 1)
        }
    }
}
