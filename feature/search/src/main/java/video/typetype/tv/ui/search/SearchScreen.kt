package video.typetype.tv.ui.search

import video.typetype.tv.ui.util.tryLoad
import video.typetype.tv.ui.components.ScreenFailure
import video.typetype.tv.ui.util.UiMessage
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import video.typetype.tv.resources.R
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.PluginService
import video.typetype.tv.data.SearchResults
import video.typetype.tv.data.SearchKind
import video.typetype.tv.data.Video
import video.typetype.tv.theme.Dimens
import video.typetype.tv.ui.components.InkBackground
import video.typetype.tv.ui.components.SearchInput
import video.typetype.tv.ui.components.SearchKeyboard
import video.typetype.tv.ui.components.SystemKeyboardKeys
import video.typetype.tv.ui.util.LocalSystemKeyboard
import video.typetype.tv.ui.components.VoiceKey
import video.typetype.tv.ui.util.requestFocusWhenReady
import video.typetype.tv.ui.util.trapFocusDown
import java.io.IOException

private const val SEARCH_DEBOUNCE_MILLIS = 180L

private sealed interface ResultsState {
    data object Idle : ResultsState
    data object Loading : ResultsState
    data class Loaded(val pager: SearchPager) : ResultsState {
        val results: SearchResults get() = pager.first
    }
    data class Failed(val message: UiMessage) : ResultsState
}

@Composable
fun SearchScreen(
    repository: ContentRepository,
    session: SearchSession,
    onOpen: (Video) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var state by remember { mutableStateOf<ResultsState>(ResultsState.Idle) }
    val scope = rememberCoroutineScope()
    val firstKey = remember { FocusRequester() }
    val resultsEntry = remember { FocusRequester() }
    val kindTab = remember { FocusRequester() }
    var ideas by remember { mutableStateOf<List<String>>(emptyList()) }
    var searchAttempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { ideas = tryLoad({}) { repository.searchIdeas() }.orEmpty() }
    var moveFocusToResults by remember { mutableStateOf(false) }
    val restoreId = remember { session.restoreVideoId }
    var pendingRestore by remember { mutableStateOf(restoreId != null) }
    val hasEntry = when (val current = state) {
        ResultsState.Idle -> true
        ResultsState.Loading, is ResultsState.Failed -> false
        is ResultsState.Loaded -> current.results.size > 0
    }
    LaunchedEffect(Unit) {
        if (restoreId == null) firstKey.requestFocusWhenReady()
    }
    val context = LocalContext.current
    val voice = rememberVoiceSearch()
    fun listen() = voice.start { sentence ->
        session.query = SearchInput.fromSpeech(sentence)
        moveFocusToResults = true
    }
    val askMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listen() else voice.refused()
    }
    val onVoice = {
        when {
            voice.listening -> voice.stop()
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> listen()
            else -> askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    LaunchedEffect(session.voiceRequested) {
        if (!session.voiceRequested) return@LaunchedEffect
        session.voiceRequested = false
        if (voice.available && !voice.listening) onVoice()
    }
    var plugins by remember { mutableStateOf(emptyList<PluginService>()) }
    LaunchedEffect(repository) {
        plugins = try {
            repository.pluginServices()
        } catch (_: IOException) {
            // The built-in services still search; the next visit asks for the plugin services again.
            emptyList()
        }
    }
    LaunchedEffect(session.query, session.source, session.kind, searchAttempt) {
        val query = session.query
        if (query.isBlank() && !session.kind.browsable) {
            state = ResultsState.Idle
            return@LaunchedEffect
        }
        state = ResultsState.Loading
        delay(SEARCH_DEBOUNCE_MILLIS)
        var failed: UiMessage? = null
        val source = session.source
        val kind = session.kind
        val found = tryLoad({ failed = it }) { repository.search(query, source, kind) }
        state = found?.let { ResultsState.Loaded(SearchPager(repository, query, source, kind, it, scope)) }
            ?: ResultsState.Failed(failed ?: UiMessage(R.string.load_error_generic))
    }
    LaunchedEffect(state, moveFocusToResults) {
        val loaded = state as? ResultsState.Loaded
        if (moveFocusToResults && loaded != null) {
            if (loaded.results.size > 0) resultsEntry.requestFocusWhenReady() else firstKey.requestFocusWhenReady()
            moveFocusToResults = false
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val typed = SearchInput.typed(event.utf16CodePoint)
                when {
                    typed != null -> session.query = SearchInput.append(session.query, typed)
                    event.key == Key.Backspace -> session.query = SearchInput.delete(session.query)
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
    ) {
        InkBackground()
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = Dimens.SafeStart, end = Dimens.SafeEnd, top = Dimens.TabContentTop),
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SourceButton(session.source) {
                    session.source = nextSource(session.source, repository.searchSources + plugins)
                    session.kind = SearchKind.available(session.source).first()
                }
                SearchKindTabs(session.source, session.kind, { session.kind = it }, kindTab)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(44.dp)) {
                Column(Modifier.width(480.dp).trapFocusDown()) {
                    QueryField(session.query, ideas, voice)
                    Spacer(Modifier.height(12.dp))
                    val voiceKey = if (voice.available) VoiceKey(voice.listening, onVoice) else null
                    if (LocalSystemKeyboard.current) {
                        SystemKeyboardKeys(
                            query = session.query,
                            onQueryChange = { session.query = it },
                            onSearch = { moveFocusToResults = true },
                            onClear = { session.query = "" },
                            firstKey = firstKey,
                            rightEdgeTarget = if (hasEntry) resultsEntry else null,
                            voice = voiceKey,
                        )
                    } else {
                        SearchKeyboard(
                            onCharacter = { session.query = SearchInput.append(session.query, it) },
                            onDelete = { session.query = SearchInput.delete(session.query) },
                            onClear = { session.query = "" },
                            firstKey = firstKey,
                            rightEdgeTarget = if (hasEntry) resultsEntry else null,
                            voice = voiceKey,
                        )
                    }
                }
                Crossfade(
                    targetState = state,
                    animationSpec = tween(220),
                    modifier = Modifier.weight(1f).fillMaxHeight().trapFocusDown(),
                    label = "search-results",
                ) { current ->
                    when (current) {
                        ResultsState.Idle -> {
                            val ideasScroll = rememberScrollState()
                            MessagePanel(
                                title = stringResource(R.string.search_start_title),
                                body = stringResource(R.string.search_start_body),
                                scroll = ideasScroll,
                            ) {
                                RecentSearches(
                                    queries = ideas,
                                    onPick = {
                                        session.query = it
                                        moveFocusToResults = true
                                    },
                                    entry = resultsEntry,
                                    onFirstFocused = { scope.launch { ideasScroll.animateScrollTo(0) } },
                                )
                            }
                        }
                        ResultsState.Loading -> ResultsSkeleton(Modifier.padding(top = 26.dp))
                        is ResultsState.Failed -> ScreenFailure(current.message, onRetry = { searchAttempt++ })
                        is ResultsState.Loaded -> if (current.results.size == 0) {
                            MessagePanel(
                                title = stringResource(R.string.search_empty_title),
                                body = stringResource(R.string.search_empty_body),
                            )
                        } else if (current.results.playlists.isNotEmpty()) {
                            PlaylistResults(
                                current.pager.playlists,
                                onOpen = { onOpenPlaylist(it.url) },
                                entry = resultsEntry,
                                paging = CollectionPaging(current.pager.loadingMore, current.pager::loadMore),
                            )
                        } else if (current.results.channels.isNotEmpty()) {
                            ChannelResults(
                                current.pager.channels,
                                onOpen = { onOpenChannel(it.url) },
                                entry = resultsEntry,
                                paging = CollectionPaging(current.pager.loadingMore, current.pager::loadMore),
                            )
                        } else {
                            ResultList(
                                results = current.pager.videos,
                                loadingMore = current.pager.loadingMore,
                                onNearEnd = current.pager::loadMore,
                                onOpen = {
                                    session.restoreVideoId = it.id
                                    onOpen(it)
                                },
                                entry = resultsEntry,
                                restoreId = restoreId?.takeIf { pendingRestore },
                                onRestored = { pendingRestore = false },
                            )
                        }
                    }
                }
            }
        }
    }
}
