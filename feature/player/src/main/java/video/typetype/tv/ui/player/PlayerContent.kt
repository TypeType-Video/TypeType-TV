package video.typetype.tv.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import video.typetype.tv.data.BulletComment
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.PlaybackSetup
import video.typetype.tv.data.Video
import video.typetype.tv.playback.PlayerHandle
import video.typetype.tv.theme.Dimens
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.TwitchUrls
import video.typetype.tv.ui.detail.CommentsState
import video.typetype.tv.ui.detail.VideoActivityController
import video.typetype.tv.ui.player.danmaku.DanmakuOverlay
import video.typetype.tv.ui.player.panel.PanelScene
import video.typetype.tv.ui.player.panel.PlayerPanelHost
import video.typetype.tv.ui.player.panel.SheetWidth
import video.typetype.tv.ui.screensaver.HoldScreensaver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue

private const val NOTICE_VISIBLE_MILLIS = 5_000L
private val CHAT_WIDTH = 320.dp

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerContent(
    handle: PlayerHandle,
    video: Video?,
    queue: List<Video>,
    previous: Video?,
    setup: PlaybackSetup,
    qualityCap: Int?,
    choices: PlayerChoices,
    bulletComments: List<BulletComment>,
    repository: ContentRepository,
    onQualityChange: (Int?) -> Unit,
    onAudioChange: (String) -> Unit,
    onPlayerError: (PlaybackException) -> Unit,
    onOpenNext: (Video) -> Unit,
    modifier: Modifier = Modifier,
    onOpenChannel: (String) -> Unit = {},
    onOpenPlaylist: (String) -> Unit = {},
    startWithControls: Boolean = true,
    openingMessage: Int? = null,
) {
    val player = handle.player
    val preferences = setup.preferences
    val next = queue.firstOrNull()
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player.pause() }
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val state = rememberPlayerUiState(player, handle.isRecording, liveOverSabr = handle.isLive && !handle.adaptsInPlace)
    val session = remember(player) { PlayerSession(player, state, startWithControls) }
    RemotePlaybackEffect(player, state, session, video)
    val captionIndex = choices.captionIndex
    val speedIndex = choices.speedIndex
    var commentsOn by remember(handle) { mutableStateOf(!preferences.hideComments) }
    val root = remember { FocusRequester() }
    val seek = remember { FocusRequester() }
    val play = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val activity = remember(video?.id) { VideoActivityController(repository, scope) }
    val comments = remember(video?.id) { CommentsState(video?.id.orEmpty(), repository, scope) }
    var captionStyles by remember(handle) { mutableStateOf(preferences.captionStyles) }
    LaunchedEffect(video?.id) { video?.let { activity.load(it) } }

    val currentOnError by rememberUpdatedState(onPlayerError)
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                currentOnError(error)
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    // A recording still growing plays as a live but is a video to resume; the live itself saves its recording's spot.
    RecordPlayback(video.takeUnless { handle.isLive && !handle.isRecording }, player, repository)
    RecordLiveRecording(video.takeIf { handle.isLive && !handle.isRecording }, player, repository)
    ReportPresence(video, handle.isLive, player, repository)
    SkipSponsorSegments(setup.sponsorSegments, preferences.skipSponsors, preferences.muteSponsors, player, session.notice)
    LaunchedEffect(handle, captionIndex) { handle.selectCaption(handle.captionLanguages.getOrNull(captionIndex - 1)?.tag) }
    LaunchedEffect(handle, speedIndex) { player.setPlaybackSpeed(SPEED_CHOICES[speedIndex]) }
    AudioOnlyEffect(player, choices.audioOnly)
    HoldScreensaver(state.isPlaying && !choices.audioOnly)

    val autoAdvance = !state.isLive && preferences.autoplay && next != null && !session.upNext.dismissed
    val currentAutoAdvance by rememberUpdatedState(autoAdvance)
    WarmNextVideo(next, autoAdvance, state)
    val countdownSeconds = preferences.autoplayCountdownSeconds
    val upNextWindow = { UpNextTimeline.windowMillis(state.durationMillis, countdownSeconds) }
    val inUpNextWindow by remember(state, countdownSeconds) {
        derivedStateOf { UpNextTimeline.inWindow(state.positionMillis, state.durationMillis, upNextWindow()) }
    }
    val upNextVisible = autoAdvance && !state.isEnded && !session.controlsVisible && session.panel == null &&
        !session.scrub.active && inUpNextWindow
    val endScreenShown = setup.endScreens.isNotEmpty() && !choices.audioOnly && !state.isEnded &&
        !session.controlsVisible && session.panel == null && !session.scrub.active
    val endScreenVisible by remember(state, setup.endScreens) {
        derivedStateOf { setup.endScreens.any { it.isVisibleAt(state.positionMillis) } }
    }
    val sponsorLabel by remember(state, setup.sponsorSegments) {
        derivedStateOf { SponsorLabels.current(state.positionMillis, setup.sponsorSegments) }
    }

    ControlsTimingEffects(session, state, root = root, seek = seek, play = play)
    val noticeVisible = session.notice.segment != null && !session.controlsVisible && session.panel == null
    // Counted from the skip, not from when the notice shows: a skip made while the controls were open must not
    // come back later, nor let Left undo it long after.
    LaunchedEffect(session.notice.segment) {
        if (session.notice.segment != null) {
            delay(NOTICE_VISIBLE_MILLIS)
            session.notice.dismiss()
        }
    }
    LaunchedEffect(state.isEnded) {
        if (!state.isEnded) return@LaunchedEffect
        session.controlsVisible = false
        if (currentAutoAdvance) next?.let(onOpenNext)
    }

    BackHandler(enabled = session.handlesBack(upNextVisible)) { session.back(upNextVisible) }
    val playPrevious = previousAction(player, previous, onOpenNext)
    val remoteKeys = remoteKeyActions(player, state, session, choices, handle.captionLanguages.size, { next?.let(onOpenNext) }, playPrevious)
    Box(
        // The window has no background of its own; with the chat column the picture is letterboxed, and the
        // strips around it would otherwise keep whatever was drawn there before (the hidden controls).
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(root)
            .onPreviewKeyEvent { event ->
                handleRemoteKey(event, session.panel != null, remoteKeys) ||
                    session.onKey(event, upNextVisible, endScreenShown && endScreenVisible) { next?.let(onOpenNext) }
            }
            .focusable(),
    ) {
        val chatAvailable = handle.isLive && (video?.source == ContentSource.YouTube || video?.id?.let(TwitchUrls::channelLogin) != null)
        val chatUrl = video?.id?.takeIf { choices.chatOn && chatAvailable && !state.isEnded }
        val heights = if (handle.adaptsInPlace) state.trackHeights else handle.heights
        val opening = state.isOpening && !choices.audioOnly
        val stalled = state.isBuffering && !state.isEnded && !opening
        val repairing by handle.youtubeRepair.collectAsState()
        val stallMessage = rememberRepairMessage(repairing, waiting = stalled || opening, key = opening)
        // With the live chat on, the picture keeps the left part of the screen and the chat its own column,
        // as YouTube's TV app does, so no message covers the stream.
        // A side panel takes the right of the screen and the picture shrinks into what is left, whole.
        val pictureEnd = when {
            chatUrl != null -> CHAT_WIDTH
            session.panel.let { it != null && it != PlayerPanel.Playlists } -> SheetWidth
            else -> 0.dp
        }
        Box(Modifier.fillMaxSize().padding(end = pictureEnd)) {
            PlayerVideoSurface(player, captionStyles)
            AudioOnlyPoster(video, choices.audioOnly)
            if (commentsOn && bulletComments.isNotEmpty()) {
                DanmakuOverlay(bulletComments, state, SPEED_CHOICES[speedIndex])
            }
            EndScreenLayer(
                elements = setup.endScreens,
                state = state,
                shown = endScreenShown,
                focused = session.endScreenFocused,
                onFocusedChange = { focused ->
                    session.endScreenFocused = focused
                    if (!focused) runCatching { root.requestFocus() }
                },
                onOpen = { element ->
                    session.endScreenFocused = false
                    openEndScreen(element, onOpenNext, onOpenPlaylist, onOpenChannel)
                },
            )
            BufferingSpinner(stalled || openingMessage != null && !opening, Modifier.align(Alignment.Center))
            YoutubeRepairLine((stallMessage ?: openingMessage).takeUnless { opening }, Modifier.align(Alignment.Center))
            Column(
                modifier = Modifier.align(Alignment.TopEnd).padding(end = Dimens.SafeEnd, top = Dimens.SafeTop + 12.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (choices.statsOn) PlaybackStatsOverlay(player, decoder = { handle.videoDecoder })
                SponsorLabelBadge(sponsorLabel.takeIf { preferences.showCurrentSegment && session.panel == null })
            }
        }
        if (chatUrl != null) {
            LiveChatLayer(
                chatUrl,
                repository,
                underControls = session.controlsVisible,
                modifier = Modifier.align(Alignment.TopEnd).width(CHAT_WIDTH).fillMaxHeight(),
            )
        }
        OpeningPoster(video, opening, message = openingMessage ?: stallMessage)
        val current = video
        if (current != null) {
            PlayerControlsLayer(
                video = current,
                handle = handle,
                state = state,
                session = session,
                choices = choices,
                activity = activity,
                preferences = playerPreferences(
                    handle, heights, qualityCap, preferences.maxHeight, captionIndex,
                    commentsAvailable = bulletComments.isNotEmpty() || chatAvailable,
                    commentsOn = if (chatAvailable) choices.chatOn else commentsOn,
                    commentsAreChat = chatAvailable,
                    commentsPanelAvailable = !current.isLive,
                    seekbarIcon = preferences.seekbarIcon,
                ),
                onToggleComments = { if (chatAvailable) choices.chatOn = !choices.chatOn else commentsOn = !commentsOn },
                queue = queue,
                onPrevious = playPrevious,
                onOpenNext = onOpenNext,
                setup = setup,
                seek = seek,
                play = play,
            )
        }
        SponsorSkipNotice(
            segment = session.notice.segment.takeIf { noticeVisible },
            modifier = Modifier.align(Alignment.BottomStart).padding(start = Dimens.SafeStart, bottom = Dimens.SafeBottom + 8.dp),
        )
        UpNextCardHost(
            next = next,
            visible = upNextVisible,
            fill = { UpNextTimeline.fill(state.positionMillis, state.durationMillis, upNextWindow()) },
            secondsLeft = { UpNextTimeline.secondsLeft(state.positionMillis, state.durationMillis) },
            onPlayNow = { next?.let(onOpenNext) },
            modifier = Modifier.align(Alignment.BottomEnd),
        )
        EndedOverlay(
            visible = state.isEnded && !autoAdvance,
            next = next,
            onPlayNext = { next?.let(onOpenNext) },
            onReplay = {
                player.seekTo(0L)
                player.play()
            },
            liveEnded = handle.isLive,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
        if (current != null) {
            PlayerPanelHost(
                panel = session.panel,
                onPanel = {
                    if (session.panel == PlayerPanel.Menu) session.panelFromMenu = true
                    if (it == null) session.menuEntry = null
                    session.panel = it
                    if (it == null) session.controlsVisible = true
                },
                openedFromMenu = session.panelFromMenu,
                scene = PanelScene(
                    video = current,
                    queue = queue,
                    positionMillis = { state.positionMillis },
                    activity = activity,
                    comments = comments,
                    repository = repository,
                    scope = scope,
                    choices = choices,
                    captionStyles = captionStyles,
                    captionsAvailable = handle.captionLanguages.isNotEmpty(),
                    onCaptionStyles = { styles ->
                        captionStyles = styles
                        scope.launch { saveCaptionStyles(repository, styles) }
                    },
                    onSeek = { player.seekTo(it) },
                    onOpenVideo = onOpenNext,
                    onOpenChannel = onOpenChannel,
                    menuEntry = session.menuEntry,
                    onMenuEntry = { session.menuEntry = it },
                    qualityHeights = heights,
                    qualitySelected = qualityCap ?: preferences.maxHeight,
                    playingHeight = player.videoSize.height.takeIf { it > 0 },
                    audioTracks = handle.audioTracks,
                    audioTrackId = handle.audioTrackId,
                    onAudio = { id ->
                        session.panel = null
                        session.controlsVisible = true
                        onAudioChange(id)
                    },
                    onQuality = { cap ->
                        session.panel = null
                        session.controlsVisible = true
                        onQualityChange(cap)
                    },
                ),
            )
        }
    }
}
