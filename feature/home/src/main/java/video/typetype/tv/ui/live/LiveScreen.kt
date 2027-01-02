package video.typetype.tv.ui.live

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.LiveContent
import video.typetype.tv.data.PluginService
import video.typetype.tv.data.Shelf
import video.typetype.tv.data.Video
import video.typetype.tv.data.device.LiveServices
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Dimens
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.FadeVisibility
import video.typetype.tv.ui.components.InkBackground
import video.typetype.tv.ui.components.ScreenFailure
import video.typetype.tv.ui.components.ShelfRow
import video.typetype.tv.ui.components.ShelfSkeleton
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.home.HomeAnchor
import video.typetype.tv.ui.home.LaterRow
import video.typetype.tv.ui.home.LaterRows
import video.typetype.tv.ui.home.ServicesMenu
import video.typetype.tv.ui.util.UiMessage
import video.typetype.tv.ui.util.tryLoad

private const val SKELETON_ROWS = 3

// A category row is asked for when it comes this many rows below the last one on screen.
private const val LATER_AHEAD = 2

// Kept by the app while it runs, so coming back from a live lands on the card it was opened from.
class LiveSession {
    var content by mutableStateOf<LiveContent?>(null)
    var anchor by mutableStateOf<HomeAnchor?>(null)
    val later = LaterRows()

    // What Down reaches from the top bar: the rows start behind the bar, so a plain focus search never enters them.
    val rowsEntry = FocusRequester()

    // The services button, which Down reaches from the right end of the bar while it is on screen.
    val servicesEntry = FocusRequester()
    var servicesShown by mutableStateOf(false)
        internal set
}

// Twitch and the lives of the plugin services: rows only, so the remote moves down between them and sideways inside one,
// like the home.
@Composable
fun LiveScreen(repository: ContentRepository, session: LiveSession, services: LiveServices, onOpen: (Video) -> Unit) {
    var failure by remember { mutableStateOf<UiMessage?>(null) }
    var attempt by remember { mutableStateOf(0) }
    val available by services.available.collectAsState()
    val chosen by services.current.collectAsState()
    val twitch = ContentSource.Twitch in chosen
    LaunchedEffect(repository, attempt, twitch) {
        // A refused link is asked about again: it may have been renewed in the settings since.
        if (twitch && session.content?.linkRefused != false) {
            session.content = tryLoad({ failure = it }) { repository.liveTab() } ?: session.content
        }
    }
    val pluginRows = available.filter { it in chosen }.filterIsInstance<PluginService>().map { it.liveShelfId }
    val loaded = session.content
    val content = when {
        !twitch -> LiveContent(emptyList(), pluginRows)
        loaded != null -> loaded.copy(later = pluginRows + loaded.later)
        // Twitch out of reach does not take the plugins with it.
        failure != null && pluginRows.isNotEmpty() -> LiveContent(emptyList(), pluginRows)
        else -> null
    }
    val restore = remember(session) { session.anchor }
    var pendingRestore by remember(session) { mutableStateOf(true) }
    var focusedRow by remember(session) { mutableIntStateOf(restore?.shelfIndex ?: 0) }
    // Only at the top of the tab: down in the rows the button would sit over them. One service leaves nothing to choose.
    val servicesShown = available.size > 1 && focusedRow == 0
    DisposableEffect(session, servicesShown) {
        session.servicesShown = servicesShown
        onDispose { session.servicesShown = false }
    }
    Box(Modifier.fillMaxSize()) {
        InkBackground()
        when {
            content == null && failure != null -> ScreenFailure(failure, onRetry = {
                failure = null
                attempt++
            })
            content == null -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = Dimens.TabContentTop, bottom = 56.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.RowGap),
            ) {
                items(SKELETON_ROWS) { ShelfSkeleton() }
            }
            content.shelves.isEmpty() && session.later.visible(content.later).isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                TextLabel(stringResource(R.string.live_tab_empty), Type.Meta)
            }
            else -> LiveRows(
                content = content,
                session = session,
                repository = repository,
                restore = restore,
                pendingRestore = pendingRestore,
                onRestored = { pendingRestore = false },
                onFocusRow = { focusedRow = it },
                aboveRows = session.servicesEntry.takeIf { servicesShown },
                onOpen = onOpen,
            )
        }
        FadeVisibility(servicesShown, Modifier.align(Alignment.TopEnd)) {
            ServicesMenu(
                available = available,
                chosen = chosen,
                onToggle = { service ->
                    // Rows that come and go under the open menu do not take the focus from it.
                    pendingRestore = false
                    if (service is PluginService) session.later.retry(service.liveShelfId)
                    services.toggle(service)
                },
                entry = session.servicesEntry,
                below = session.rowsEntry,
                menuDescription = R.string.live_services_menu,
                serviceDescription = R.string.live_service_toggle,
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun LiveRows(
    content: LiveContent,
    session: LiveSession,
    repository: ContentRepository,
    restore: HomeAnchor?,
    pendingRestore: Boolean,
    onRestored: () -> Unit,
    onFocusRow: (Int) -> Unit,
    aboveRows: FocusRequester?,
    onOpen: (Video) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val later = session.later.visible(content.later)
    LaunchedEffect(content) {
        // The rows themselves are read too: when one leaves, the next one takes its place without any scroll.
        snapshotFlow {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            session.later.visible(content.later).take((last + LATER_AHEAD + 1 - content.shelves.size).coerceAtLeast(0))
        }.collect { ids ->
            ids.forEach { id -> session.later.request(id, scope) { repository.liveShelf(id) } }
        }
    }
    LaunchedEffect(Unit) {
        restore?.let { listState.scrollToItem(it.shelfIndex) }
    }
    val row: @Composable (Int, Shelf) -> Unit = { shelfIndex, shelf ->
        ShelfRow(
            shelf = shelf,
            onOpen = { video, itemIndex ->
                session.anchor = HomeAnchor(shelfIndex, itemIndex)
                onOpen(video)
            },
            // The first card takes focus on a first visit, as the subscriptions tab does with its first chip.
            restoreIndex = when {
                !pendingRestore -> null
                restore == null -> 0.takeIf { shelfIndex == 0 }
                else -> restore.itemIndex.takeIf { restore.shelfIndex == shelfIndex }
            },
            onRestored = onRestored,
            onFocusVideo = { onFocusRow(shelfIndex) },
            // Up from the first row passes the services button on the way to the bar, as on the home.
            modifier = if (shelfIndex != 0 || aboveRows == null) Modifier else {
                Modifier
                    .focusProperties { exit = { if (it == FocusDirection.Up) aboveRows else FocusRequester.Default } }
                    .focusGroup()
            },
        )
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().focusRequester(session.rowsEntry),
        contentPadding = PaddingValues(top = Dimens.TabContentTop, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.RowGap),
    ) {
        itemsIndexed(content.shelves, key = { _, shelf -> shelf.id }) { index, shelf ->
            if (index == 0 && content.linkRefused) {
                // Inside the first row, so the rows keep the numbers the screen comes back to.
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.RowGap)) {
                    TextLabel(
                        text = stringResource(R.string.live_twitch_refused),
                        style = Type.Body,
                        maxLines = 2,
                        modifier = Modifier.padding(start = Dimens.SafeStart, end = Dimens.SafeEnd),
                    )
                    row(index, shelf)
                }
            } else {
                row(index, shelf)
            }
        }
        itemsIndexed(later, key = { _, id -> id }) { index, id ->
            when (val state = session.later.state(id)) {
                is LaterRow.Ready -> row(content.shelves.size + index, state.shelf)
                else -> ShelfSkeleton()
            }
        }
    }
}
