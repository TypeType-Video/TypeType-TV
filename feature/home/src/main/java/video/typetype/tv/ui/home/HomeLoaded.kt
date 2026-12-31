package video.typetype.tv.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.HiddenPlace
import video.typetype.tv.data.HomeContent
import video.typetype.tv.data.Shelf
import video.typetype.tv.data.Video
import video.typetype.tv.data.VideoService
import video.typetype.tv.data.PluginService
import video.typetype.tv.theme.Dimens
import video.typetype.tv.ui.components.Backdrop
import video.typetype.tv.ui.components.CardListing
import video.typetype.tv.ui.components.FadeVisibility
import video.typetype.tv.ui.components.InkBackground
import video.typetype.tv.ui.components.LocalCardListing
import video.typetype.tv.ui.components.LocalStreamPrewarm
import video.typetype.tv.ui.components.ShelfRow
import video.typetype.tv.ui.components.ShelfSkeleton
import video.typetype.tv.ui.util.LocalScreenCovered
import video.typetype.tv.ui.util.bringWholeIntoView
import video.typetype.tv.ui.util.requestFocusWhenReady

private const val HERO_ROTATION_MILLIS = 9_000L

// A preview plays the whole video, so the rotation gives it a while instead of waiting for its end.
private const val HERO_PREVIEW_MILLIS = 30_000L
private const val BACKDROP_SETTLE_MILLIS = 260L
private const val PENDING_SKELETON_SHELVES = 2

// The hero comes before the shelves in the list.
private const val ITEMS_BEFORE_SHELVES = 1

// A later row is asked for when it comes this many items below the last one on screen.
private const val LATER_AHEAD = 2

@Composable
internal fun HomeLoaded(
    content: HomeContent,
    session: HomeSession,
    repository: ContentRepository,
    available: List<VideoService>,
    chosen: Set<VideoService>,
    onToggle: (VideoService) -> Boolean,
    onOpen: (Video) -> Unit,
    onPlay: (Video) -> Unit,
) {
    var focusedCard by remember { mutableStateOf<Video?>(null) }
    val heroIndex = session.heroIndex
    val hero = content.featured.getOrNull(heroIndex)
    val listState = rememberLazyListState()
    val playRequester = session.heroEntry
    val moreInfoRequester = remember { FocusRequester() }
    val refreshEntry = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val prewarm = LocalStreamPrewarm.current
    val restoreAnchor = remember { session.anchor }
    var pendingRestore by remember { mutableStateOf(restoreAnchor != null) }

    // The hero holds the focus for an instant when the video menu closes: the card that gets it back stops this scroll.
    var scrollToHero by remember { mutableStateOf<Job?>(null) }
    // After a video is taken out of a row, the focus goes to the one that took its place, or to the top with the row.
    var afterRemoval by remember { mutableStateOf<HomeAnchor?>(null) }
    fun backToTop() {
        focusedCard = null
        scope.launch {
            listState.scrollToItem(0)
            playRequester.requestFocusWhenReady()
        }
    }

    var previewPlaying by remember { mutableStateOf(false) }
    var focusedShelf by remember { mutableIntStateOf(-1) }
    val recommended = remember(content) { session.recommendedFor(content) }
    val slot = content.recommendedSlot
    LaunchedEffect(recommended) {
        recommended?.awaitRows { repository.recommendedRows(null, chosen) }
    }
    // Rows that arrive while focus is below their place wait, so nothing moves under the user.
    LaunchedEffect(recommended?.arrived, focusedShelf) {
        if (recommended?.arrived != null && focusedShelf < slot) recommended.applyArrived()
    }
    val before = content.shelves.take(slot)
    val after = content.shelves.drop(slot)
    val middle = recommended?.visible.orEmpty()
    val skeletons = if (recommended?.pending == true) PENDING_SKELETON_SHELVES else 0
    val extraPluginRows = (chosen - session.services.orEmpty())
        .filterIsInstance<PluginService>()
        .sortedBy { it.serviceId }
        .map { it.trendingShelfId }
    val laterIds = content.later + extraPluginRows
    val later = session.later.visible(laterIds)
    val laterShelfIndex = slot + middle.size + after.size
    val laterItem = ITEMS_BEFORE_SHELVES + before.size + skeletons + middle.size + after.size
    LaunchedEffect(content, laterIds, chosen, laterItem) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.collect { last ->
            session.later.visible(laterIds).forEachIndexed { index, id ->
                if (laterItem + index <= last + LATER_AHEAD) {
                    session.later.request(id, scope) { repository.homeShelf(id, chosen) }
                }
            }
        }
    }
    val heroInView = focusedCard == null && !LocalScreenCovered.current
    // Keyed on the index too, so a video picked with the remote gets its full time.
    LaunchedEffect(content, heroInView, previewPlaying, heroIndex) {
        if (!heroInView || content.featured.size < 2) return@LaunchedEffect
        delay(if (previewPlaying) HERO_PREVIEW_MILLIS else HERO_ROTATION_MILLIS)
        session.stepHero(1)
    }
    LaunchedEffect(Unit) {
        if (restoreAnchor == null) {
            playRequester.requestFocusWhenReady()
        } else {
            val skipped = if (restoreAnchor.shelfIndex >= slot) skeletons else 0
            listState.scrollToItem(restoreAnchor.shelfIndex + ITEMS_BEFORE_SHELVES + skipped)
        }
    }

    // Back from a row returns to the top first, as on other TV apps; only Back from the top leaves.
    BackHandler(enabled = focusedCard != null && (hero != null || focusedShelf > 0)) { backToTop() }

    val target = focusedCard ?: hero
    var shown by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        // Only card focus waits, so a fast scroll through a row does not load every backdrop; the hero
        // rotation changes title and image together.
        if (focusedCard != null) delay(BACKDROP_SETTLE_MILLIS)
        shown = target
    }
    val rowsAlpha by animateFloatAsState(if (session.reloading) 0.45f else 1f, tween(220), label = "home-reloading")
    Box(Modifier.fillMaxSize()) {
        // Nothing below paints the screen: without a picture the previous page would stay visible behind the rows.
        val picture = shown
        if (picture == null) {
            InkBackground()
        } else {
            Backdrop(picture.thumbnailUrl, focusY = picture.focusY, preview = picture, onPreviewPlaying = { previewPlaying = it })
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.RowGap),
        ) {
            item(key = "hero") {
                if (hero == null) {
                    Spacer(Modifier.height(Dimens.TabContentTop - Dimens.RowGap))
                } else {
                    HeroBlock(
                        video = hero,
                        index = heroIndex,
                        count = content.featured.size,
                        playRequester = playRequester,
                        moreInfoRequester = moreInfoRequester,
                        onPlay = { onPlay(hero) },
                        onOpen = { onOpen(hero) },
                        // Right goes on to the refresh button after the last video; Left stops at the first.
                        onStep = { step ->
                            val next = content.featured.getOrNull(session.heroIndex + step)
                            if (next != null) {
                                session.stepHero(step)
                                prewarm?.focus(next)
                            } else if (step > 0) {
                                scope.launch { refreshEntry.requestFocusWhenReady() }
                            }
                        },
                        onFocusHero = {
                            focusedCard = null
                            focusedShelf = -1
                            prewarm?.focus(hero)
                            scrollToHero = scope.launch { listState.animateScrollToItem(0) }
                        },
                        modifier = Modifier.bringWholeIntoView().padding(bottom = 6.dp).graphicsLayer { alpha = rowsAlpha },
                    )
                }
            }
            val shelfRow: @Composable (Int, Shelf) -> Unit = { shelfIndex, shelf ->
                val paged = recommended?.takeIf { holder -> holder.shelves.any { it.id == shelf.id } }
                val loadMore = paged?.let { holder -> { holder.loadMore(shelf.id, scope) { cursor -> repository.recommendedRows(cursor, chosen) } } }
                val listing = HiddenPlace.entries.firstOrNull { it.id == shelf.id }?.let { place ->
                    CardListing.Place(place) { hidden ->
                        val index = shelf.videos.indexOfFirst { it.id == hidden.id }
                        val last = shelf.videos.lastIndex - 1
                        session.remove(place, hidden)
                        if (last < 0) backToTop() else afterRemoval = HomeAnchor(shelfIndex, index.coerceIn(0, last))
                    }
                }
                CompositionLocalProvider(LocalCardListing provides listing) {
                    ShelfRow(
                        shelf = shelf,
                        onOpen = { video, itemIndex ->
                            session.anchor = HomeAnchor(shelfIndex, itemIndex)
                            onOpen(video)
                        },
                        onFocusVideo = {
                            scrollToHero?.cancel()
                            focusedCard = it
                            focusedShelf = shelfIndex
                            if (shelf.id == paged?.shelves?.lastOrNull()?.id) loadMore?.invoke()
                        },
                        restoreIndex = (afterRemoval ?: restoreAnchor?.takeIf { pendingRestore })
                            ?.takeIf { it.shelfIndex == shelfIndex }
                            ?.itemIndex,
                        onRestored = {
                            pendingRestore = false
                            afterRemoval = null
                        },
                        loadingMore = paged?.loadingRow == shelf.id,
                        onNearEnd = loadMore,
                        modifier = Modifier
                            .graphicsLayer { alpha = rowsAlpha }
                            .then(if (hero == null && shelfIndex == 0) Modifier.focusRequester(playRequester) else Modifier),
                    )
                }
            }
            itemsIndexed(before, key = { _, shelf -> shelf.id }) { shelfIndex, shelf -> shelfRow(shelfIndex, shelf) }
            items(skeletons, key = { "recommended-skeleton-$it" }) { ShelfSkeleton() }
            itemsIndexed(middle + after, key = { _, shelf -> shelf.id }) { index, shelf -> shelfRow(slot + index, shelf) }
            itemsIndexed(later, key = { _, id -> "later-$id" }) { index, id ->
                when (val row = session.later.state(id)) {
                    is LaterRow.Ready -> shelfRow(laterShelfIndex + index, row.shelf)
                    else -> ShelfSkeleton()
                }
            }
        }
        // Only at the top of the home: down in the rows the button would sit over them.
        FadeVisibility(focusedCard == null, Modifier.align(Alignment.TopEnd)) {
            HomeServicesMenu(
                available = available,
                chosen = chosen,
                onToggle = onToggle,
                entry = session.servicesEntry,
                refreshEntry = refreshEntry,
                below = playRequester,
                before = if (hero == null) FocusRequester.Default else moreInfoRequester,
                refreshing = session.reloading,
                onRefresh = session::refresh,
            )
        }
    }
}
