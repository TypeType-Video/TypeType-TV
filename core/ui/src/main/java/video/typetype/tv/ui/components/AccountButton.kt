package video.typetype.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.AccountBadge
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type

// The profile picture as a button. The focused one says whose it is and what OK does, on its left: it sits at the very
// edge of the screen.
@Composable
internal fun AccountButton(account: AccountBadge, animated: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val name = account.name ?: stringResource(R.string.settings_guest)
    val description = stringResource(R.string.who_watches_switch_description, name)
    Box(modifier, contentAlignment = Alignment.TopEnd) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier.semantics {
                role = Role.Button
                contentDescription = description
            },
            shape = CircleShape,
            focusedScale = FOCUSED_SCALE,
            interactionSource = source,
        ) {
            Avatar(account, animated, Modifier.clearAndSetSemantics { })
        }
        if (focused) {
            BasicText(
                stringResource(R.string.who_watches_switch, name),
                style = Type.Meta.copy(color = Palette.TextHigh),
                maxLines = 1,
                modifier = Modifier
                    .layout { measurable, _ ->
                        val text = measurable.measure(Constraints())
                        layout(0, 0) { text.place(-text.width, LABEL_TOP.roundToPx()) }
                    }
                    .background(Palette.Scrim, Shapes.Chip)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .clearAndSetSemantics { },
            )
        }
    }
}

private val LABEL_TOP = 38.dp
private const val FOCUSED_SCALE = 1.12f
