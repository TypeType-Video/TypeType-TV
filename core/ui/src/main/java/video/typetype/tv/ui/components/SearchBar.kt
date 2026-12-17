package video.typetype.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type

/**
 * The wide search field used with the keyboard of the system. The field turns white when it has focus and opens the
 * system keyboard only on OK, so moving through the screen with the remote never covers it with a keyboard.
 */
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    placeholder: String,
    field: FocusRequester,
    modifier: Modifier = Modifier,
    voice: VoiceKey? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    var pressed by remember { mutableStateOf(false) }
    // Read only until OK: the TV shows its keyboard as soon as an editable field gets focus.
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(editing) { if (editing) keyboard?.show() }
    val typeHint = stringResource(R.string.search_bar_type)
    val container = if (focused) Palette.TextHigh else Palette.Surface
    val content = if (focused) Palette.Ink else Palette.TextHigh
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(Shapes.Button)
            .background(container)
            .border(2.dp, if (focused) Palette.TextHigh else Palette.SurfaceRaised, Shapes.Button)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (voice != null) VoiceOrb(voice, barFocused = focused)
        BasicTextField(
            value = query,
            onValueChange = { onQueryChange(it.take(SearchInput.MAX_LENGTH)) },
            modifier = Modifier
                .weight(1f)
                .padding(start = if (voice == null) 14.dp else 0.dp)
                .focusRequester(field)
                .onFocusChanged { if (!it.isFocused) editing = false }
                .semantics { contentDescription = "$placeholder. $typeHint" }
                .onPreviewKeyEvent { event ->
                    // A text field keeps the arrows for its cursor; with a remote they move to the rest of the screen.
                    arrowDirection(event.key)?.let { direction ->
                        if (event.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
                        return@onPreviewKeyEvent true
                    }
                    val ok = event.key == Key.DirectionCenter || event.key == Key.Enter
                    // The release of the OK that opened this screen lands here too; only a press made here opens it.
                    when {
                        !ok -> Unit
                        event.type == KeyEventType.KeyDown -> pressed = true
                        event.type == KeyEventType.KeyUp && pressed -> {
                            pressed = false
                            if (editing) keyboard?.show() else editing = true
                        }
                    }
                    ok
                },
            singleLine = true,
            readOnly = !editing,
            textStyle = Type.Headline.copy(color = content),
            cursorBrush = SolidColor(Palette.Accent),
            interactionSource = source,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onSearch = {
                editing = false
                keyboard?.hide()
                onSearch()
            }),
            decorationBox = { inner ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            BasicText(placeholder, style = Type.Headline.copy(color = Palette.TextLow), maxLines = 1)
                        }
                        inner()
                    }
                    if (focused && !editing) {
                        BasicText(typeHint, style = Type.Meta.copy(color = Palette.TextLow), modifier = Modifier.padding(start = 12.dp))
                    }
                }
            },
        )
        trailing()
    }
}

private fun arrowDirection(key: Key): FocusDirection? = when (key) {
    Key.DirectionLeft -> FocusDirection.Left
    Key.DirectionRight -> FocusDirection.Right
    Key.DirectionUp -> FocusDirection.Up
    Key.DirectionDown -> FocusDirection.Down
    else -> null
}

@Composable
private fun VoiceOrb(voice: VoiceKey, barFocused: Boolean) {
    val description = stringResource(if (voice.listening) R.string.voice_stop else R.string.voice_search)
    FocusSurface(
        onClick = voice.onClick,
        modifier = Modifier.size(44.dp).semantics { contentDescription = description },
        shape = CircleShape,
        focusedScale = 1.08f,
    ) { focused ->
        val back = when {
            focused -> Palette.TextHigh
            voice.listening -> Palette.Accent
            barFocused -> Palette.Ink
            else -> Palette.SurfaceRaised
        }
        Box(Modifier.size(44.dp).background(back), contentAlignment = Alignment.Center) {
            Glyph(if (voice.listening) Icons.Rounded.Stop else Icons.Rounded.Mic, if (focused) Palette.Ink else Palette.TextHigh, 22)
        }
    }
}
