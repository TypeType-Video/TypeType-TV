package video.typetype.tv.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.random.Random
import video.typetype.tv.resources.R
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.TwitchUrls
import video.typetype.tv.data.Video
import video.typetype.tv.navigation.PlaylistQueue
import video.typetype.tv.navigation.start
import video.typetype.tv.theme.Dimens
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.Backdrop
import video.typetype.tv.ui.components.InkBackground
import video.typetype.tv.ui.components.PillButton
import video.typetype.tv.ui.components.ScreenFailure
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.components.VideoCard
import video.typetype.tv.ui.util.playlistByline
import video.typetype.tv.ui.util.requestFocusWhenReady
import video.typetype.tv.ui.util.metaLine

private const val GRID_COLUMNS = 3
private const val PREFETCH_ROWS = 2

@Composable
fun PlaylistScreen(
    url: String,
    kind: CollectionKind,
    repository: ContentRepository,
    onOpen: (Video, PlaylistQueue?) -> Unit,
    onPlay: (Video, PlaylistQueue) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val state = remember(url, kind) { PlaylistState(url, kind, repository, scope) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    LaunchedEffect(url, attempt) { state.load() }
    val page = state.page
    if (page == null) {
        if (state.failure != null) ScreenFailure(state.failure, onRetry = { attempt++ }, modifier = modifier)
        else InkBackground(modifier)
        return
    }
    val entry = remember { FocusRequester() }
    // A Twitch category lists lives: it is not a playlist the server can save, nor one to play in a row.
    val lives = TwitchUrls.categorySlug(url) != null
    val savable = kind.savable && !lives
    val playable = !lives && state.videos.isNotEmpty()
    LaunchedEffect(url, playable) { if (savable || playable) entry.requestFocusWhenReady() }
    val gridState = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= state.videos.size - GRID_COLUMNS * PREFETCH_ROWS
        }
    }
    LaunchedEffect(nearEnd, state.videos.size) { if (nearEnd) state.loadMore() }
    Box(modifier.fillMaxSize().background(Palette.Ink)) {
        // The playlist's own picture fills the background, as a video does on its page.
        Backdrop(page.playlist.thumbnailUrl ?: state.videos.firstOrNull()?.thumbnailUrl)
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(GRID_COLUMNS),
            modifier = Modifier.fillMaxSize().padding(start = Dimens.SafeStart, end = Dimens.SafeEnd),
            contentPadding = PaddingValues(top = Dimens.SafeTop + Dimens.TopNavHeight + 12.dp, bottom = 48.dp, start = 8.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    PlaylistHeader(
                        state = state,
                        entry = entry,
                        savable = savable,
                        onPlay = if (!playable) null else { shuffled: Boolean ->
                            state.queue(shuffleSeed = if (shuffled) Random.nextLong() else null).start(onPlay)
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
            items(state.videos, key = { it.id }) { video ->
                VideoCard(video = video, onClick = { onOpen(video, if (lives) null else state.queue()) })
            }
        }
    }
}

@Composable
private fun PlaylistHeader(state: PlaylistState, entry: FocusRequester, savable: Boolean, onPlay: ((Boolean) -> Unit)?) {
    val page = state.page ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            TextLabel(page.playlist.title, Type.Display, maxLines = 2)
            Spacer(Modifier.height(6.dp))
            TextLabel(
                metaLine(
                    playlistByline(page.playlist),
                    page.playlist.count.takeIf { it > 0 }?.let { stringResource(R.string.playlist_video_count, it.toString()) },
                ),
                Type.Meta,
                maxLines = 1,
            )
        }
        if (onPlay != null) {
            PillButton(
                label = stringResource(R.string.playlist_play_all),
                icon = Icons.Rounded.PlayArrow,
                onClick = { onPlay(false) },
                emphasized = true,
                modifier = Modifier.focusRequester(entry),
            )
            PillButton(
                label = stringResource(R.string.playlist_shuffle),
                icon = Icons.Rounded.Shuffle,
                onClick = { onPlay(true) },
            )
        }
        if (savable) Column(horizontalAlignment = Alignment.End) {
            PillButton(
                label = stringResource(if (state.saved) R.string.playlist_saved else R.string.playlist_save),
                icon = if (state.saved) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                onClick = state::toggleSaved,
                emphasized = !state.saved && onPlay == null,
                modifier = if (onPlay == null) Modifier.focusRequester(entry) else Modifier,
            )
            if (state.saveFailed) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(240.dp)) {
                    TextLabel(stringResource(R.string.detail_action_failed), Type.Meta.copy(color = Palette.Accent), maxLines = 2)
                }
            }
        }
    }
}
