package video.typetype.tv.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import video.typetype.tv.data.device.AccountSettings
import video.typetype.tv.data.device.SearchKeyboardChoice
import video.typetype.tv.ui.util.LocalSystemKeyboard
import video.typetype.tv.AppContainer
import video.typetype.tv.data.AccountBadge
import video.typetype.tv.data.AccountInitials
import video.typetype.tv.data.InstanceUrls
import video.typetype.tv.data.device.ScreensaverSettings
import video.typetype.tv.data.device.StandbySettings
import video.typetype.tv.data.device.UpdateSettings
import video.typetype.tv.data.session.SessionState
import video.typetype.tv.ui.remote.LocalRemotePlayback
import video.typetype.tv.ui.remote.LocalWatchQueue
import video.typetype.tv.ui.remote.RemoteControlHost
import video.typetype.tv.ui.remote.RemotePlaybackSlot
import video.typetype.tv.ui.remote.RemoteRoutes
import video.typetype.tv.ui.util.tryLoad

@OptIn(UnstableApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun SignedInApp(
    container: AppContainer,
    state: SessionState.SignedIn,
    scope: CoroutineScope,
    onChangeInstance: () -> Unit,
    onSwitchAccount: () -> Unit,
) {
    val session = container.session
    val activity = LocalActivity.current
    val services = remember(state.backend, state.profile.id) { container.services(state.backend, state.profile) }
    val repository = services.repository
    val playback = services.playback
    val performance by container.performance.current.collectAsState()
    val searchKeyboard by container.interfaceSettings.searchKeyboard.collectAsState()
    val guest = state.profile.isGuest
    val accounts by session.accounts.all.collectAsState()
    val accountName = accounts.firstOrNull { it.id == state.profile.id }?.name ?: state.profile.publicUsername
    LaunchedEffect(state.profile.id) {
        if (!guest) tryLoad({}) { state.backend.api.account().name }?.let(session::nameAccount)
    }
    val screensaver by container.screensaver.current.collectAsState()
    var screensaverRequests by remember { mutableIntStateOf(0) }
    var wakeRequests by remember { mutableIntStateOf(0) }
    var screensaverShowing by remember { mutableStateOf(false) }
    val remoteRoutes = remember(state.profile.id) { RemoteRoutes() }
    val remotePlayback = remember(state.profile.id) { RemotePlaybackSlot() }
    if (!guest) {
        RemoteControlHost(
            station = container.reach.station,
            identity = container.remoteIdentity,
            routes = remoteRoutes,
            playback = remotePlayback,
            screensaverShowing = screensaverShowing,
            followShortLink = { code -> tryLoad({}) { repository.followShortLink(code) } },
            onWake = {
                wakeRequests++
                session.cancelAccountChoice()
            },
        )
    }
    ScreensaverHost(
        screensaver,
        artwork = { repository.screensaverArt() },
        startRequests = screensaverRequests,
        wakeRequests = wakeRequests,
        onShowing = { screensaverShowing = it },
    ) {
        CompositionLocalProvider(
            LocalRemotePlayback provides remotePlayback,
            LocalWatchQueue provides remoteRoutes.queue,
            LocalSystemKeyboard provides (searchKeyboard == SearchKeyboardChoice.System),
        ) { AppRoot(
            repository = repository,
            playback = playback,
            connectivity = container.connectivity,
            account = AccountBadge(
                initials = AccountInitials.of(accountName, guest),
                name = accountName.takeUnless { guest },
                imageUrl = InstanceUrls.resolve(state.backend.apiBase, state.profile.avatarUrl),
            ),
            onSettingsAction = { action ->
                scope.launch {
                    when (action) {
                        "sign-out" -> session.signOut()
                        "change-instance" -> onChangeInstance()
                        AccountSettings.SWITCH -> onSwitchAccount()
                        "forget-certificate" -> session.forgetCertificate()
                        "mark-notifications-read" -> tryLoad({}) { repository.markNotificationsRead() }
                        "forget-decoders" -> container.decoderFailures.forget()
                        UpdateSettings.CHECK_NOW -> container.updates.checkNow()
                        ScreensaverSettings.START_NOW -> screensaverRequests++
                        StandbySettings.ID -> {
                            container.reach.standby.update(StandbySettings.ID, "true")
                            activity?.let(container.reach.selfStart::ask)
                        }
                    }
                }
            },
            onSwitchAccount = onSwitchAccount,
            performance = performance,
            updates = container.updates,
            homeServices = container.homeServices,
            liveServices = container.liveServices,
            remoteRoutes = remoteRoutes,
        ) }
    }
}
