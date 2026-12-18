package video.typetype.tv.ui.subscriptions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import video.typetype.tv.data.HiddenPlace
import video.typetype.tv.data.Video
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Dimens
import video.typetype.tv.ui.components.CardListing
import video.typetype.tv.ui.components.InkBackground
import video.typetype.tv.ui.components.LocalCardListing
import video.typetype.tv.ui.util.requestFocusWhenReady
import video.typetype.tv.ui.util.trapFocusDown

private const val PREFETCH_ROWS = 2

@Composable
fun SubscriptionsScreen(
    session: SubscriptionsSession,
    onOpen: (Video) -> Unit,
    onHidden: (Video) -> Unit,
    modifier: Modifier = Modifier,
) {
    val feed = session.feed
    val channels = session.channels
    var pickerOpen by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val selectedChip = remember { FocusRequester() }
    val restorer = remember { FocusRequester() }
    val restoreId = remember(feed) { session.restoreId }
    var pendingRestore by remember(feed) { mutableStateOf(restoreId != null) }
    // Where the focus goes after a video is hidden (to the one that took its place) or the newer ones are shown.
    var focusNext by remember(feed) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    // A channel's own page is not the feed: nothing is hidden from it.
    val listing = if (session.channel != null) null else remember(feed) {
        CardListing.Place(HiddenPlace.Subscriptions) { hidden ->
            focusNext = feed.remove(hidden)?.id
            if (focusNext == null) scope.launch { selectedChip.requestFocusWhenReady() }
            onHidden(hidden)
        }
    }
    LaunchedEffect(channels, attempt) { channels.load() }
    var pickerOpens by remember { mutableIntStateOf(0) }
    LaunchedEffect(channels, attempt, pickerOpens) { session.loadGroups() }
    LaunchedEffect(session.groups) { if (session.groups.isEmpty()) pickerOpen = false }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(feed, attempt) {
        feed.load()
        if (session.watched) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { feed.watch() }
    }
    LaunchedEffect(Unit) { if (restoreId == null) selectedChip.requestFocusWhenReady() }
    Box(modifier.fillMaxSize()) {
        InkBackground()
        if (channels.channels?.isEmpty() == true && session.groups.isEmpty()) {
            EmptyPane(
                icon = Icons.Rounded.Groups,
                titleRes = R.string.subscriptions_empty_channels_title,
                bodyRes = R.string.subscriptions_empty_channels_body,
                modifier = Modifier.fillMaxSize().padding(top = Dimens.TabContentTop),
            )
            return@Box
        }
        val wait by session.feedWait.collectAsState()
        val gridState = rememberLazyGridState()
        val videos = feed.videos
        val restore = focusNext ?: restoreId?.takeIf { pendingRestore }
        val restoreIndex = restore?.let { id -> videos?.indexOfFirst { it.id == id }?.let { if (it >= 0) it + 1 else -1 } }
        RestoreGridFocus(gridState, restoreIndex, restorer, selectedChip) {
            pendingRestore = false
            focusNext = null
        }
        val nearEnd by remember(videos?.size) {
            derivedStateOf {
                val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                last >= gridState.layoutInfo.totalItemsCount - FEED_COLUMNS * PREFETCH_ROWS
            }
        }
        LaunchedEffect(feed, nearEnd, videos?.size) { if (nearEnd) feed.loadMore() }
        val news = feed.news
        val newsButton = remember { FocusRequester() }
        var gridFocused by remember { mutableStateOf(false) }
        var stripFocused by remember { mutableStateOf(false) }
        var newsFocused by remember { mutableStateOf(false) }
        val inVideos = gridFocused && !stripFocused
        val atTop by remember { derivedStateOf { gridState.firstVisibleItemIndex == 0 } }
        // The viewer is not among the videos yet: the newer ones take their place without a question.
        LaunchedEffect(news) { if (news != null && !inVideos && !pendingRestore && atTop) feed.showNews() }
        BackHandler(enabled = news != null && inVideos && !newsFocused) {
            scope.launch {
                gridState.scrollToItem(0)
                newsButton.requestFocusWhenReady()
            }
        }
        CompositionLocalProvider(LocalCardListing provides listing) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(FEED_COLUMNS),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = Dimens.TabContentTop)
                    .onFocusChanged { gridFocused = it.hasFocus }
                    .trapFocusDown(),
                contentPadding = PaddingValues(start = Dimens.SafeStart, end = Dimens.SafeEnd, top = 8.dp, bottom = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                item(key = "channels", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Box(Modifier.onFocusChanged { stripFocused = it.hasFocus }) {
                            ChannelStrip(
                                channels.channels, session.channel, session::select, selectedChip,
                                session.group, session.ungrouped, session.groups.isNotEmpty(),
                                onOpenPicker = {
                                    pickerOpen = true
                                    pickerOpens++
                                },
                            )
                        }
                        if (news != null) {
                            val focus = Modifier.onFocusChanged {
                                newsFocused = it.hasFocus
                                if (it.hasFocus) scope.launch { gridState.animateScrollToItem(0) }
                            }
                            FeedNewsButton(news, newsButton, focus) {
                                feed.showNews()
                                focusNext = feed.videos?.firstOrNull()?.id
                            }
                        }
                    }
                }
                feedItems(
                    feed = feed,
                    wait = wait,
                    channels = channels.channels.orEmpty(),
                    onOpen = {
                        session.restoreId = it.id
                        onOpen(it)
                    },
                    onRetry = { attempt++ },
                    restoreId = restore,
                    restorer = restorer,
                )
            }
        }
        if (news != null && inVideos && !atTop) {
            FeedNewsReminder(news, Modifier.align(Alignment.TopCenter).padding(top = Dimens.TabContentTop + 8.dp))
        }
    }
    if (pickerOpen) {
        SubscriptionGroupPicker(session.groups, session.group, session.ungrouped, onDismiss = { pickerOpen = false }) { group, ungrouped ->
            pickerOpen = false
            session.selectGroup(group, ungrouped)
        }
    }
}
