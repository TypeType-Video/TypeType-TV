package video.typetype.tv.data.session

import okhttp3.HttpUrl
import video.typetype.tv.data.dto.UserProfileDto

sealed interface SessionState {
    data object Starting : SessionState

    data object Unconfigured : SessionState

    // The setup screen is open over a working session: nothing is forgotten until another server is connected.
    data class ChangingInstance(val previous: SessionState) : SessionState

    // Someone picks who watches. Opened over the app, previous is what Back returns to; at launch nothing is below.
    data class Choosing(val apiBase: HttpUrl, val currentSlot: String?, val previous: SessionState?) : SessionState

    // Someone signs in next to the accounts already on this TV.
    data class Adding(val backend: Backend, val slot: String, val choosing: Choosing) : SessionState

    data class Reconnecting(val backend: Backend, val failedAttempts: Int) : SessionState

    data class SignedOut(val backend: Backend, val notice: SignOutReason? = null) : SessionState

    data class SignedIn(val backend: Backend, val profile: UserProfileDto) : SessionState
}

enum class SignOutReason {
    Expired,
}

fun SessionState.activeBackend(): Backend? = when (this) {
    is SessionState.SignedIn -> backend
    is SessionState.SignedOut -> backend
    is SessionState.Reconnecting -> backend
    is SessionState.ChangingInstance -> previous.activeBackend()
    is SessionState.Choosing -> previous?.activeBackend()
    is SessionState.Adding -> backend
    SessionState.Starting, SessionState.Unconfigured -> null
}

// The app under the screens opened over it, null when there is none yet.
fun SessionState.app(): SessionState? = when (this) {
    is SessionState.ChangingInstance -> previous
    is SessionState.Choosing -> previous
    is SessionState.Adding -> choosing.previous
    else -> this
}

internal fun SessionState.withApp(next: SessionState): SessionState = when (this) {
    is SessionState.ChangingInstance -> copy(previous = next)
    is SessionState.Choosing -> if (previous == null) this else copy(previous = next)
    is SessionState.Adding -> if (choosing.previous == null) this else copy(choosing = choosing.copy(previous = next))
    else -> next
}
