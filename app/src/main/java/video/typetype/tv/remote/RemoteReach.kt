package video.typetype.tv.remote

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import video.typetype.tv.data.device.PreferencesDeviceStore
import video.typetype.tv.data.device.RemoteIdentity
import video.typetype.tv.data.device.StandbySettings
import video.typetype.tv.data.remote.RemoteControlLink
import video.typetype.tv.data.session.SessionManager
import video.typetype.tv.data.session.SessionState
import video.typetype.tv.data.session.app

// How the other screens of an account reach this TV, with the app open or closed.
class RemoteReach(context: Context, private val session: SessionManager, identity: RemoteIdentity) {
    val selfStart = SelfStart(context)
    val standby = StandbySettings(PreferencesDeviceStore(context)) { selfStart.allowed }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val question = OpenQuestion(session, scope)

    private val lines = session.state
        .map { state -> (state.app() as? SessionState.SignedIn)?.takeUnless { it.profile.isGuest } }
        .distinctUntilChanged { old, new -> old?.backend === new?.backend && old?.profile?.id == new?.profile?.id }
        .map { it?.let { account -> RemoteControlLink(account.backend.api.remote) } }

    val station = RemoteStation(lines, identity, standby.current, bringUp = selfStart::open)

    // The account may still be loading: the answer waits for it instead of saying no.
    val whenClosed: Flow<Boolean> = combine(session.state, standby.current) { state, wanted ->
        wanted && when (val app = state.app()) {
            is SessionState.SignedIn -> !app.profile.isGuest
            is SessionState.SignedOut, SessionState.Unconfigured -> false
            else -> true
        }
    }.distinctUntilChanged()

    private val running by lazy {
        selfStart.watch(standby::refresh)
        scope.launch { station.run() }
    }

    fun start() {
        running
    }

    fun shown(visible: Boolean) {
        if (visible) {
            standby.refresh()
            question.comeBack(called = station.starting)
        }
        station.shown(visible)
        if (!visible && standby.current.value) question.leave()
    }

    // On screen, the app restores the account itself, after asking who watches.
    suspend fun restoreAccount() {
        if (!station.visible && session.state.value == SessionState.Starting) session.restore(ask = false)
    }
}
