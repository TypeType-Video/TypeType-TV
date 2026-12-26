package video.typetype.tv.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import video.typetype.tv.data.BulletComment
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.Video
import video.typetype.tv.navigation.Route
import video.typetype.tv.data.net.Connectivity
import video.typetype.tv.data.net.throughYoutubeRepair
import video.typetype.tv.playback.PlaybackProvider
import video.typetype.tv.ui.remote.LocalWatchQueue
import video.typetype.tv.ui.util.tryLoad

@Composable
fun PlayerScreen(
    route: Route.Player,
    repository: ContentRepository,
    playback: PlaybackProvider,
    connectivity: Connectivity,
    onOpenNext: (Video, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOpenChannel: (String) -> Unit = {},
    onOpenPlaylist: (String) -> Unit = {},
) {
    val videoId = route.videoId
    val preview = route.preview
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val choices = remember(videoId) { PlayerChoices(audioOnly = route.audioOnly) }
    val controller = remember(videoId) {
        PlaybackController(context, videoId, repository, playback, connectivity, choices, scope, fromStart = route.fromStart)
    }
    val playlist = route.playlist
    var related by remember(videoId) { mutableStateOf<List<Video>>(emptyList()) }
    var comments by remember(videoId) { mutableStateOf<List<BulletComment>>(emptyList()) }
    LaunchedEffect(videoId) { controller.start() }
    LaunchedEffect(videoId) { playlist?.loadAhead(videoId) }
    val watchQueue = LocalWatchQueue.current
    LaunchedEffect(videoId) { watchQueue?.started(videoId) }
    // The videos queued from a phone come first, then the rest of a playlist; the related ones only follow the last of
    // them, as on the web.
    val upcoming = watchQueue?.videos.orEmpty() + playlist?.upcoming(videoId).orEmpty()
    LaunchedEffect(videoId, upcoming.isEmpty()) {
        if (upcoming.isEmpty()) related = runCatching { throughYoutubeRepair { repository.related(videoId) } }.getOrDefault(emptyList())
    }
    val queue = upcoming.ifEmpty { related }
    LaunchedEffect(videoId) { comments = tryLoad({}) { throughYoutubeRepair { repository.bulletComments(videoId) } }.orEmpty() }
    DisposableEffect(controller) { onDispose { controller.release() } }
    val repairMessage = rememberRepairMessage(controller.repairing, waiting = true, key = controller.openings)
    when (val phase = controller.phase) {
        is PlaybackPhase.Playing -> {
            FrameDropWatch(phase.handle.player) { controller.framesStruggling(phase.handle) }
            PlayerContent(
                handle = phase.handle,
                video = controller.video ?: preview,
                queue = queue,
                previous = playlist?.previous(videoId),
                startWithControls = !route.continued,
                setup = controller.setup,
                qualityCap = controller.qualityCap,
                choices = choices,
                bulletComments = comments,
                repository = repository,
                onQualityChange = controller::setQuality,
                onAudioChange = controller::setAudioTrack,
                onPlayerError = { error -> controller.onPlayerError(phase.handle, error) },
                onOpenNext = { onOpenNext(it, choices.audioOnly) },
                modifier = modifier,
                openingMessage = repairMessage,
                onOpenChannel = onOpenChannel,
                onOpenPlaylist = onOpenPlaylist,
            )
        }
        is PlaybackPhase.Reconnecting -> ReconnectingPanel(phase.attempt, phase.offline, modifier)
        is PlaybackPhase.Failed -> PlayerFailure(
            phase.message,
            onRetry = controller::retry,
            onStartOver = controller::startOver.takeIf { phase.canStartOver },
            modifier = modifier,
            video = controller.video ?: preview,
        )
        PlaybackPhase.Opening -> OpeningPoster(controller.video ?: preview, visible = true, modifier = modifier, message = repairMessage)
    }
}
