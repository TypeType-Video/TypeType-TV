package video.typetype.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.util.UiLink

private val CODE_SIZE = 132.dp

@Composable
fun LinkCode(link: UiLink, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        QrCode(link.url, stringResource(link.description), CODE_SIZE)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TextLabel(stringResource(link.caption), Type.Body, maxLines = 2)
            TextLabel(link.url, Type.Meta, maxLines = 1)
        }
    }
}
