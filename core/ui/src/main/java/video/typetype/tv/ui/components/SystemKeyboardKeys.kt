package video.typetype.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Type

/**
 * The keys shown instead of the TypeType keyboard when the viewer chose the keyboard of the system: one wide key
 * opens it, the query itself stays in the field above. Focus alone never opens it, so moving through the screen with
 * the remote does not cover it with a keyboard.
 */
@Composable
fun SystemKeyboardKeys(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    firstKey: FocusRequester,
    rightEdgeTarget: FocusRequester?,
    modifier: Modifier = Modifier,
    voice: VoiceKey? = null,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val description = stringResource(R.string.search_system_keyboard)
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    var pressed by remember { mutableStateOf(false) }
    // Read only until OK: the TV shows its keyboard as soon as an editable field gets focus.
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(editing) { if (editing) keyboard?.show() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value = query,
            onValueChange = { onQueryChange(it.take(SearchInput.MAX_LENGTH)) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .focusRequester(firstKey)
                .onFocusChanged { if (!it.isFocused) editing = false }
                .routeRightTo(rightEdgeTarget)
                .semantics {
                    role = Role.Button
                    contentDescription = description
                }
                .onPreviewKeyEvent { event ->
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
            interactionSource = source,
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Search,
                autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(onSearch = {
                editing = false
                keyboard?.hide()
                onSearch()
            }),
            decorationBox = { field ->
                val container = if (focused) Palette.TextHigh else Palette.SurfaceRaised
                val content = if (focused) Palette.Ink else Palette.TextHigh
                Row(
                    modifier = Modifier.fillMaxSize().clip(Shapes.Key).background(container).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Glyph(Icons.Rounded.Keyboard, content, 24)
                    BasicText(description, style = Type.Key.copy(color = content), modifier = Modifier.weight(1f))
                    // The field must be laid out for the system keyboard to type into it; the query shows above.
                    Box(Modifier.size(1.dp).alpha(0f)) { field() }
                }
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
            Spacer(Modifier.weight(if (voice == null) 3f else 2f))
        }
    }
}
