package video.typetype.tv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.SettingItem
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.ui.components.PillButton
import video.typetype.tv.ui.components.TvOverlay
import video.typetype.tv.ui.components.TvTextField
import video.typetype.tv.ui.util.requestFocusWhenReady

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun TextSettingEditor(item: SettingItem.Text, current: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    var text by remember(item.id) { mutableStateOf(current) }
    val field = remember { FocusRequester() }
    val saveButton = remember { FocusRequester() }
    LaunchedEffect(item.id) { field.requestFocusWhenReady() }
    val save = {
        val clean = text.trim()
        if (clean.isNotEmpty()) onSave(clean)
    }
    TvOverlay(onClose) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(Shapes.Panel)
                .background(Palette.Surface)
                .padding(24.dp)
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TvTextField(
                value = text,
                onValueChange = { text = it.take(item.maxLength) },
                label = stringResource(item.titleRes),
                modifier = Modifier.focusRequester(field).focusProperties { down = saveButton },
                imeAction = ImeAction.Done,
                onImeAction = save,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    label = stringResource(R.string.settings_text_save),
                    icon = Icons.Rounded.Check,
                    onClick = save,
                    emphasized = true,
                    modifier = Modifier.focusRequester(saveButton),
                )
                PillButton(label = stringResource(R.string.confirm_cancel), icon = Icons.Rounded.Close, onClick = onClose)
            }
        }
    }
}
