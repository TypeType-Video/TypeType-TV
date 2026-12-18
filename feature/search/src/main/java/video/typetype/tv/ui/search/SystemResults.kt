package video.typetype.tv.ui.search

import kotlinx.coroutines.launch
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.Video
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Dimens
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.CardSkeleton
import video.typetype.tv.ui.components.ScreenFailure
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.components.VideoCard
import video.typetype.tv.ui.util.LoadMoreNearEnd
import video.typetype.tv.ui.util.requestFocusWhenReady

private const val GRID_COLUMNS = 4
private val GridGap = 18.dp
private val TrendingCardWidth = 206.dp
private val PanelHeight = 320.dp

/**
 * Everything below the search bar in one grid: the kinds, the suggestions, then the results four to a row. Moving
 * down into the results scrolls the words above away, so two full rows of cards fit; the words keep their place in
 * the grid whatever the results do, so the focus never drops when a page loads.
 */
@Composable
internal fun SystemResults(
    state: ResultsState,
    session: SearchSession,
    content: SystemSearchContent,
    focus: SystemSearchFocus,
    restoreId: String?,
    actions: ResultsActions,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    val loaded = (state as? ResultsState.Loaded)?.takeIf { it.results.size > 0 }
    val pager = loaded?.pager
    val showSuggestions = session.query.isNotBlank() && content.suggestions.isNotEmpty()
    val before = 2 + (if (showSuggestions) 1 else 0)
    val found = when {
        pager == null -> 0
        loaded.results.playlists.isNotEmpty() -> pager.playlists.size
        loaded.results.channels.isNotEmpty() -> pager.channels.size
        else -> pager.videos.size
    }
    LoadMoreNearEnd(gridState, before + found) { pager?.loadMore() }
    val restorer = remember { FocusRequester() }
    val videos = pager?.videos.orEmpty()
    LaunchedEffect(restoreId, videos) {
        if (restoreId == null || pager == null) return@LaunchedEffect
        val index = videos.indexOfFirst { it.id == restoreId }
        if (index >= 0) {
            gridState.scrollToItem(before + index)
            restorer.requestFocusWhenReady()
        } else {
            focus.resultsEntry.requestFocusWhenReady()
        }
        actions.onRestored()
    }
    var inside by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Back from the results returns to the search bar first, as Back from a row of Home returns to its top.
    BackHandler(enabled = inside) {
        scope.launch { gridState.scrollToItem(0) }
        focus.field.requestFocus()
    }
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(GRID_COLUMNS),
        modifier = modifier.onFocusChanged { inside = it.hasFocus },
        contentPadding = PaddingValues(top = 16.dp, bottom = 48.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(GridGap),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        wide("kinds") { PlainKindTabs(session.source, session.kind, { session.kind = it }, focus.kindTab) }
        if (showSuggestions) {
            wide("suggestions") { Words(stringResource(R.string.search_suggestions)) { WordRow(content.suggestions, Icons.Rounded.Search, onPick) } }
        }
        when {
            state is ResultsState.Idle -> idle(content, focus.resultsEntry, onPick, actions.onOpen)
            state is ResultsState.Loading -> wide("loading") { GridSkeleton() }
            state is ResultsState.Failed -> wide("failed") { Box(Modifier.height(PanelHeight)) { ScreenFailure(state.message, onRetry = actions.onRetry) } }
            loaded == null -> wide("empty") {
                Box(Modifier.height(PanelHeight)) {
                    MessagePanel(stringResource(R.string.search_empty_title), stringResource(R.string.search_empty_body))
                }
            }
            else -> {
                wide("count") { TextLabel(pluralStringResource(R.plurals.search_results, found, found), Type.Label) }
                val entry = focus.resultsEntry
                when {
                    loaded.results.playlists.isNotEmpty() -> itemsIndexed(loaded.pager.playlists, key = { _, it -> "p:${it.url}" }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { index, playlist ->
                        PlaylistRow(playlist, { actions.onOpenPlaylist(playlist.url) }, if (index == 0) Modifier.focusRequester(entry) else Modifier)
                    }
                    loaded.results.channels.isNotEmpty() -> itemsIndexed(loaded.pager.channels, key = { _, it -> "c:${it.url}" }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { index, channel ->
                        ChannelRow(channel, { actions.onOpenChannel(channel.url) }, if (index == 0) Modifier.focusRequester(entry) else Modifier)
                    }
                    else -> itemsIndexed(videos, key = { _, it -> "v:${it.id}" }) { index, video ->
                        VideoCard(
                            video = video,
                            onClick = { actions.onOpen(video) },
                            modifier = when {
                                video.id == restoreId -> Modifier.focusRequester(restorer)
                                index == 0 -> Modifier.focusRequester(entry)
                                else -> Modifier
                            },
                        )
                    }
                }
                if (loaded.pager.loadingMore) wide("more") { GridSkeleton(rows = 1) }
            }
        }
    }
}

private fun LazyGridScope.idle(content: SystemSearchContent, entry: FocusRequester, onPick: (String) -> Unit, onOpen: (Video) -> Unit) {
    if (content.ideas.isNotEmpty()) {
        wide("recent") { Words(stringResource(R.string.search_recent)) { WordRow(content.ideas, Icons.Rounded.History, onPick, entry = entry) } }
    }
    if (content.trending.isNotEmpty()) {
        wide("trending") {
            Words(stringResource(R.string.search_trending)) {
                LazyRow(
                    contentPadding = PaddingValues(end = Dimens.SafeEnd, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(GridGap),
                ) {
                    items(content.trending, key = { it.id }) { video ->
                        VideoCard(video = video, onClick = { onOpen(video) }, modifier = Modifier.width(TrendingCardWidth))
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.wide(key: String, content: @Composable LazyGridItemScope.() -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }, content = content)

@Composable
private fun Words(label: String, row: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        TextLabel(label, Type.Label)
        Spacer(Modifier.height(10.dp))
        row()
    }
}

@Composable
private fun GridSkeleton(rows: Int = 2) {
    val description = stringResource(R.string.loading)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).semantics { contentDescription = description }) {
        repeat(rows) {
            Row(Modifier.padding(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(GridGap)) {
                repeat(GRID_COLUMNS) { CardSkeleton(Modifier.weight(1f)) }
            }
        }
    }
}
