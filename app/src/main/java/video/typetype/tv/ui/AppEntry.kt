@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package video.typetype.tv.ui

import android.os.Build
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import video.typetype.tv.ui.util.LocalPerformance
import video.typetype.tv.AppContainer
import video.typetype.tv.data.device.Intro
import video.typetype.tv.data.session.SessionState
import video.typetype.tv.data.session.app
import video.typetype.tv.ui.auth.LoginScreen
import video.typetype.tv.ui.auth.ReconnectScreen
import video.typetype.tv.ui.auth.SetupScreen
import video.typetype.tv.ui.auth.WhoWatchesScreen
import video.typetype.tv.ui.components.InkBackground
import video.typetype.tv.ui.splash.StartupChime
import video.typetype.tv.ui.splash.StartupSplash
import video.typetype.tv.ui.util.LocalScreenCovered

@OptIn(UnstableApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun AppEntry(container: AppContainer) {
    val session = container.session
    val scope = rememberCoroutineScope()
    val state by session.state.collectAsStateWithLifecycle()
    // Opened from another screen: whoever sent a video gets that video, on the account that sent it.
    val called = remember { container.reach.station.starting }
    LaunchedEffect(Unit) { if (!called || session.state.value !is SessionState.SignedIn) session.restore(ask = !called && container.asksAtLaunch) }
    val intro = remember { container.performance.current.value.intro }
    var splash by rememberSaveable { mutableStateOf(intro != Intro.Off && !called) }
    // The first screen is composed behind the intro so it is ready when it ends, but drawing it under an opaque
    // splash would only slow the intro down.
    var covered by rememberSaveable { mutableStateOf(splash) }
    val context = LocalContext.current
    val chime = remember { StartupChime(context.applicationContext) }
    DisposableEffect(chime) { onDispose { chime.release() } }
    // Changing the server or the person opens a screen over the app, which stays as it was below: Back returns to it
    // and gives the focus back to what had it, such as the Change instance row of the settings.
    val appFocus = remember { FocusRequester() }
    var restoreFocus by remember { mutableStateOf(false) }
    val changeInstance = {
        appFocus.saveFocusedChild()
        session.startInstanceChange()
    }
    val switchAccount = {
        appFocus.saveFocusedChild()
        session.startAccountChoice()
    }
    val app = state.app()
    val covering = state.takeIf { it !== app }
    LaunchedEffect(covering == null, restoreFocus) {
        if (covering != null || !restoreFocus) return@LaunchedEffect
        withFrameNanos { }
        appFocus.restoreFocusedChild()
        restoreFocus = false
    }
    // Keys are held back while the intro plays, so the remote cannot move focus into a field behind it. Before
    // Android 16 the Back key reaches Compose first, which turns it into "leave the focus group", so inside a panel
    // or on the end-of-video card the first press only moved the focus: there it goes to the back dispatcher. From
    // Android 16 predictive back is on for this target and the system sends Back to the dispatcher itself, and doing
    // it here as well would go back twice. Android 13 to 15 still send the key (seen on Android 13: two presses).
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent { event ->
            when {
                splash -> true
                event.key == Key.Back && backDispatcher != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA -> {
                    if (event.type == KeyEventType.KeyUp) backDispatcher.onBackPressed()
                    true
                }
                else -> false
            }
        },
    ) {
        CompositionLocalProvider(LocalScreenCovered provides splash) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent { if (!covered) drawContent() }
                    .focusRequester(appFocus)
                    .focusGroup(),
            ) {
                CompositionLocalProvider(LocalScreenCovered provides (splash || covering != null)) {
                    AppState(container, app ?: SessionState.Starting, scope, changeInstance, switchAccount)
                }
            }
            covering?.let { AppCover(container, it, scope, onReturn = { restoreFocus = true }) }
        }
        if (splash) {
            StartupSplash(
                chime = chime,
                onRevealing = { covered = false },
                onFinished = {
                    covered = false
                    splash = false
                },
                short = intro == Intro.Short,
            )
        }
    }
}

@Composable
private fun AppState(
    container: AppContainer,
    state: SessionState,
    scope: CoroutineScope,
    onChangeInstance: () -> Unit,
    onSwitchAccount: () -> Unit,
) {
    val session = container.session
    when (state) {
        SessionState.Unconfigured -> SetupScreen(session)
        is SessionState.Reconnecting ->
            ReconnectScreen(session, state.backend.apiBase.host, state.failedAttempts, onChangeInstance)
        is SessionState.SignedOut -> LoginScreen(state.backend, session, state.notice, onChangeInstance)
        // Nothing of one person's app is kept for the next: not the open page, not the searches, not the queue.
        is SessionState.SignedIn -> key(state.profile.id) {
            SignedInApp(container, state, scope, onChangeInstance, onSwitchAccount)
        }
        else -> InkBackground()
    }
}

// The screens opened over the app, or before there is one.
@Composable
private fun AppCover(container: AppContainer, state: SessionState, scope: CoroutineScope, onReturn: () -> Unit) {
    val session = container.session
    val performance by container.performance.current.collectAsState()
    CompositionLocalProvider(LocalPerformance provides performance) {
        when (state) {
            is SessionState.ChangingInstance -> SetupScreen(
                session,
                onCancel = {
                    onReturn()
                    session.cancelInstanceChange()
                },
            )
            is SessionState.Choosing -> {
                val accounts by session.accounts.all.collectAsState()
                val back = {
                    onReturn()
                    session.cancelAccountChoice()
                }
                WhoWatchesScreen(
                    accounts = accounts,
                    apiBase = state.apiBase,
                    currentSlot = state.currentSlot,
                    lastSlot = session.accounts.lastSlot,
                    onChoose = { if (it.slot == state.currentSlot) back() else scope.launch { session.chooseAccount(it.slot) } },
                    onAdd = session::startAdding,
                    onCancel = back.takeIf { state.previous != null },
                )
            }
            is SessionState.Adding ->
                LoginScreen(state.backend, session, notice = null, onChangeInstance = {}, onCancel = session::cancelAdding)
            else -> Unit
        }
    }
}
