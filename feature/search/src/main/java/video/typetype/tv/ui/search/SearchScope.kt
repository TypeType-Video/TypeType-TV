package video.typetype.tv.ui.search

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicVideo
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.PluginService
import video.typetype.tv.data.SearchKind
import video.typetype.tv.data.VideoService
import video.typetype.tv.resources.R
import video.typetype.tv.ui.components.Glyph
import video.typetype.tv.ui.components.PillButton
import video.typetype.tv.ui.components.ServiceMark
import video.typetype.tv.ui.components.TabStrip

// The grey TypeType-Frontend gives plugin services, readable on the focused white pill as on the dark one.
private val PluginMark = Color(0xFF8B8B93)

fun nextSource(current: VideoService, sources: List<VideoService>): VideoService =
    sources[(sources.indexOf(current) + 1) % sources.size]

@Composable
fun SourceButton(source: VideoService, onCycle: () -> Unit) {
    val name = when (source) {
        is ContentSource -> stringResource(source.labelRes)
        is PluginService -> source.name
    }
    val description = stringResource(R.string.search_source, name)
    PillButton(
        label = name,
        onClick = onCycle,
        modifier = Modifier.semantics { contentDescription = description },
        leading = {
            when (source) {
                is ContentSource -> ServiceMark(source, 20)
                is PluginService -> Glyph(Icons.Rounded.Extension, PluginMark, 20)
            }
        },
    )
}

@Composable
fun SearchKindTabs(
    source: VideoService,
    kind: SearchKind,
    onSelect: (SearchKind) -> Unit,
    openTab: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val kinds = SearchKind.available(source)
    if (kinds.size < 2) return
    TabStrip(
        tabs = kinds,
        open = kind,
        onOpen = onSelect,
        label = { stringResource(it.labelRes) },
        icon = { it.icon() },
        openTab = openTab,
        modifier = modifier,
    )
}

private fun SearchKind.icon(): ImageVector = when (this) {
    SearchKind.Videos -> Icons.Rounded.PlayCircle
    SearchKind.Playlists -> Icons.Rounded.PlaylistPlay
    SearchKind.Channels -> Icons.Rounded.AccountCircle
    SearchKind.Live -> Icons.Rounded.LiveTv
    SearchKind.Anime -> Icons.Rounded.Animation
    SearchKind.Movies -> Icons.Rounded.Movie
    SearchKind.MusicSongs -> Icons.Rounded.MusicNote
    SearchKind.MusicVideos -> Icons.Rounded.MusicVideo
    SearchKind.Categories -> Icons.Rounded.Category
}
