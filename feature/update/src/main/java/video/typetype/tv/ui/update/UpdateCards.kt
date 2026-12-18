package video.typetype.tv.ui.update

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.update.AppRelease
import video.typetype.tv.data.update.DownloadProgress
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.Glyph
import video.typetype.tv.ui.components.TextLabel

// Both cards follow the update sheets of MicroG RE by Morphe:
// https://github.com/MorpheApp/MicroG-RE, Copyright (C) 2026 Morphe, Apache License 2.0.
@Composable
internal fun VersionCard(installed: InstalledApp, release: AppRelease) {
    Card {
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
            Labelled(stringResource(R.string.update_installed_label), installed.versionName, Palette.TextMid)
            Glyph(Icons.AutoMirrored.Rounded.KeyboardArrowRight, Palette.TextMid, 24)
            Labelled(stringResource(R.string.update_new_label), release.version.toString(), Palette.TextHigh)
            if (release.apkBytes > 0) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Labelled(stringResource(R.string.update_size_label), size(release.apkBytes), Palette.TextMid)
                }
            }
        }
    }
}

@Composable
internal fun DownloadCard(progress: DownloadProgress) {
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                TextLabel(
                    if (progress.downloadedBytes == 0L) {
                        stringResource(R.string.update_connecting)
                    } else {
                        stringResource(R.string.update_progress, size(progress.downloadedBytes), size(progress.totalBytes))
                    },
                    Type.Title,
                    modifier = Modifier.weight(1f),
                )
                TextLabel(
                    stringResource(R.string.update_percent, (progress.fraction * 100).toInt()),
                    Type.Headline,
                    color = { Palette.AccentSoft },
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Palette.Glass)
                    .drawBehind { drawRect(Palette.Accent, size = Size(size.width * progress.fraction, size.height)) },
            )
            TextLabel(speed(progress), Type.Body, color = { Palette.TextMid })
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.Card)
            .background(Palette.SurfaceRaised)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) { content() }
}

@Composable
private fun Labelled(label: String, value: String, color: Color) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        TextLabel(label, Type.Meta, color = { Palette.TextMid })
        TextLabel(value, Type.Title, color = { color })
    }
}

@Composable
private fun size(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

// Empty until the speed is known: the line keeps its height, so the panel does not grow under the viewer.
@Composable
private fun speed(progress: DownloadProgress): String {
    val rate = progress.bytesPerSecond?.takeIf { it > 0 } ?: return ""
    val seconds = progress.secondsLeft ?: return stringResource(R.string.update_speed, size(rate))
    val left = if (seconds < 60) {
        val count = seconds.coerceAtLeast(1).toInt()
        pluralStringResource(R.plurals.update_seconds_left, count, count)
    } else {
        val count = ((seconds + 59) / 60).toInt()
        pluralStringResource(R.plurals.update_minutes_left, count, count)
    }
    return stringResource(R.string.update_speed_left, size(rate), left)
}
