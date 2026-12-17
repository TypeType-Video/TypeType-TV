package video.typetype.tv.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.ui.graphics.vector.ImageVector
import video.typetype.tv.data.SettingsGroup

internal fun SettingsGroup.icon(): ImageVector = when (id) {
    "account" -> Icons.Rounded.AccountCircle
    "instance" -> Icons.Rounded.Dns
    "playback" -> Icons.Rounded.PlayCircle
    "content" -> Icons.Rounded.Dashboard
    "blocked" -> Icons.Rounded.Block
    "twitch" -> Icons.Rounded.LiveTv
    "interface" -> Icons.Rounded.Keyboard
    "performance" -> Icons.Rounded.Bolt
    "screensaver" -> Icons.Rounded.Bedtime
    "remote" -> Icons.Rounded.SettingsRemote
    "updates" -> Icons.Rounded.SystemUpdate
    "about" -> Icons.Rounded.Info
    else -> Icons.Rounded.Settings
}
