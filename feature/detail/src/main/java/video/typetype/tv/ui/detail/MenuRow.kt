package video.typetype.tv.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.FocusSurface
import video.typetype.tv.ui.components.Glyph
import video.typetype.tv.ui.components.TextLabel

@Composable
internal fun MenuRow(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    FocusSurface(
        onClick = { if (enabled) onClick() },
        modifier = modifier.fillMaxWidth().semantics {
            role = Role.Button
            contentDescription = label
            if (!enabled) disabled()
        },
        shape = Shapes.Card,
        focusedScale = 1.02f,
        focusLift = 0.dp,
    ) { focused ->
        val content = if (focused) Palette.Ink else Palette.TextHigh
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (focused) Palette.TextHigh else Palette.SurfaceRaised)
                .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Glyph(icon, content, 22)
            TextLabel(label, Type.Button.copy(color = content), maxLines = 1)
        }
    }
}
