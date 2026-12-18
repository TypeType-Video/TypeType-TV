package video.typetype.tv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.ConfigurationCompat
import java.util.Locale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type

@Composable
fun SearchKeyboard(
    onCharacter: (Char) -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
    firstKey: FocusRequester,
    rightEdgeTarget: FocusRequester?,
    modifier: Modifier = Modifier,
    voice: VoiceKey? = null,
) {
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.ROOT
    val layout = remember(locale) { KeyboardLayout.forLocale(locale) }
    BoxWithConstraints(modifier) {
        val keyWidth = (maxWidth - KEY_GAP * (KeyboardLayout.WIDEST_ROW - 1)) / KeyboardLayout.WIDEST_ROW
        Column(verticalArrangement = Arrangement.spacedBy(KEY_GAP)) {
            layout.rows.forEachIndexed { rowIndex, row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KEY_GAP, Alignment.CenterHorizontally),
                ) {
                    row.forEachIndexed { index, character ->
                        val edge = if (index == row.lastIndex) Modifier.routeRightTo(rightEdgeTarget) else Modifier
                        CharacterKey(
                            character = character,
                            onClick = { onCharacter(character) },
                            modifier = Modifier
                                .then(if (rowIndex == FIRST_LETTER_ROW && index == 0) Modifier.focusRequester(firstKey) else Modifier)
                                .width(keyWidth)
                                .then(edge),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
                ActionKey(Icons.Rounded.SpaceBar, stringResource(R.string.search_space), { onCharacter(' ') }, weight = 2f)
                ActionKey(Icons.Rounded.Backspace, stringResource(R.string.search_delete), onDelete)
                ActionKey(
                    Icons.Rounded.Clear, stringResource(R.string.search_clear), onClear,
                    modifier = if (voice == null) Modifier.routeRightTo(rightEdgeTarget) else Modifier,
                )
                if (voice != null) {
                    ActionKey(
                        icon = if (voice.listening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        description = stringResource(if (voice.listening) R.string.voice_stop else R.string.voice_search),
                        onClick = voice.onClick,
                        modifier = Modifier.routeRightTo(rightEdgeTarget),
                    )
                }
            }
        }
    }
}

private val KEY_GAP = 6.dp
private const val FIRST_LETTER_ROW = 1

class VoiceKey(val listening: Boolean, val onClick: () -> Unit)

internal fun Modifier.routeRightTo(target: FocusRequester?): Modifier =
    if (target == null) this else focusProperties { right = target }

@Composable
private fun CharacterKey(
    character: Char,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KeyCap(
        onClick = onClick,
        description = character.toString(),
        modifier = modifier,
    ) { contentColor ->
        BasicText(character.uppercase(), style = Type.Key.copy(color = contentColor))
    }
}

@Composable
internal fun RowScope.ActionKey(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    weight: Float = 1f,
) {
    KeyCap(onClick = onClick, description = description, modifier = modifier.weight(weight)) { contentColor ->
        Glyph(icon, contentColor, 22)
    }
}

@Composable
internal fun KeyCap(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    content: @Composable (contentColor: androidx.compose.ui.graphics.Color) -> Unit,
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .height(48.dp)
            .semantics {
                role = Role.Button
                contentDescription = description
            },
        shape = Shapes.Key,
        focusedScale = 1.1f,
    ) { focused ->
        val container = animateColorAsState(
            targetValue = if (focused) Palette.TextHigh else Palette.SurfaceRaised,
            animationSpec = tween(120),
            label = "key-container",
        )
        val contentColor = animateColorAsState(
            targetValue = if (focused) Palette.Ink else Palette.TextHigh,
            animationSpec = tween(120),
            label = "key-content",
        )
        Box(
            modifier = Modifier.fillMaxSize().background(container.value),
            contentAlignment = Alignment.Center,
        ) {
            content(contentColor.value)
        }
    }
}
