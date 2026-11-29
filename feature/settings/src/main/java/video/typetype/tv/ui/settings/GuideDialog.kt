package video.typetype.tv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.SettingItem
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.PillButton
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.components.TvOverlay
import video.typetype.tv.ui.util.requestFocusWhenReady

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun GuideDialog(item: SettingItem.Guide, onClose: () -> Unit) {
    val close = remember { FocusRequester() }
    LaunchedEffect(item.id) { close.requestFocusWhenReady() }
    TvOverlay(onClose) {
        Column(
            modifier = Modifier
                .width(640.dp)
                .clip(Shapes.Panel)
                .background(Palette.Surface)
                .padding(28.dp)
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextLabel(stringResource(item.titleRes), Type.Headline, maxLines = 1)
            TextLabel(item.text, Type.Body.copy(color = Palette.TextHigh), maxLines = 10)
            Spacer(Modifier.height(6.dp))
            PillButton(
                label = stringResource(R.string.settings_guide_close),
                icon = Icons.Rounded.Check,
                onClick = onClose,
                emphasized = true,
                modifier = Modifier.focusRequester(close),
            )
        }
    }
}
