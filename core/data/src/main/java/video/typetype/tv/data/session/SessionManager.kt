package video.typetype.tv.data.session

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.CookieJar
import okhttp3.HttpUrl
import video.typetype.tv.data.dto.InstanceDto
import video.typetype.tv.data.dto.UserProfileDto
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.HttpClients
import video.typetype.tv.data.net.SecretStore
import video.typetype.tv.data.net.tls.CertificateInfo
import video.typetype.tv.data.net.tls.CertificateProbe
import video.typetype.tv.data.net.tls.PinTrust
import video.typetype.tv.data.net.tls.TlsPin

class SessionManager(private val store: SecretStore, private val askAtLaunch: () -> Boolean = { true }) {
    private val saved = SavedInstance(store)
    val pinTrust = PinTrust(saved::pin)
    private val certificateProbe = CertificateProbe()
    private val retryNow = Channel<Unit>(Channel.CONFLATED)
    private val mutableState = MutableStateFlow<SessionState>(SessionState.Starting)

    // Kept once made: two copies for one account would each renew the same refresh cookie, and the server signs out
    // the one that comes second.
    private val credentials = ConcurrentHashMap<String, AccountCredentials>()

    @Volatile
    private var account: AccountCredentials? = null

    @Volatile
    private var backend: Backend? = null

    val state: StateFlow<SessionState> = mutableState.asStateFlow()
    val discovery = InstanceDiscovery(HttpClients.plain(CookieJar.NO_COOKIES, pinTrust))
    val accounts = KnownAccounts(store)

    suspend fun restore(ask: Boolean = askAtLaunch()) {
        withContext(Dispatchers.IO) { restoreBlocking(ask) }
    }

    private suspend fun restoreBlocking(ask: Boolean) {
        accounts.load()
        val apiBase = saved.apiBase()
        val instance = saved.instance()
        if (apiBase == null || instance == null) {
            mutableState.value = SessionState.Unconfigured
            return
        }
        val known = accounts.all.value
        if (known.size > 1 && ask) {
            mutableState.value = SessionState.Choosing(apiBase, currentSlot = null, previous = null)
            return
        }
        val last = known.firstOrNull { it.slot == accounts.lastSlot } ?: known.firstOrNull()
        enter(last?.slot.orEmpty(), apiBase, instance)
    }

    private suspend fun enter(slot: String, apiBase: HttpUrl, instance: InstanceDto) {
        val entering = credentials(slot, apiBase)
        val built = activate(entering, apiBase, instance)
        if (entering.load() == null) {
            val expired = accounts.all.value.any { it.slot == slot }
            mutableState.value = SessionState.SignedOut(built, SignOutReason.Expired.takeIf { expired })
            return
        }
        val cached = entering.profile.get()
        if (cached == null) {
            mutableState.value = SessionState.Reconnecting(built, 0)
            reconnect(built, entering)
            return
        }
        accounts.remember(slot, cached)
        mutableState.value = SessionState.SignedIn(built, cached)
        val check = SessionCheck.of(built)
        if (backend !== built || state.value.app() !is SessionState.SignedIn) return
        when (check) {
            is SessionCheck.Valid -> {
                signedIn(built, entering, check.profile)
                refreshInstance(built, entering, check.profile)
            }
            SessionCheck.Rejected -> rejected(entering)
            SessionCheck.Unknown -> Unit
        }
    }

    // The instance was stored when it was chosen; an older app or an older server stored less than it offers now, so
    // Twitch or the recommender would stay hidden until the instance is chosen again.
    private suspend fun refreshInstance(built: Backend, of: AccountCredentials, profile: UserProfileDto) {
        val fresh = discovery.refresh(built.apiBase) ?: return
        if (fresh == built.instance || backend !== built) return
        saved.put(built.apiBase, fresh)
        val renewed = activate(of, built.apiBase, fresh)
        show(renewed, SessionState.SignedIn(renewed, profile))
    }

    private suspend fun reconnect(built: Backend, of: AccountCredentials) {
        var attempt = 0
        while (backend === built && of.current() != null) {
            val check = SessionCheck.of(built)
            if (backend !== built) return
            when (check) {
                is SessionCheck.Valid -> return signedIn(built, of, check.profile)
                SessionCheck.Rejected -> return rejected(of)
                SessionCheck.Unknown -> {
                    attempt++
                    show(built, SessionState.Reconnecting(built, attempt))
                    withTimeoutOrNull(SessionCheck.retryDelayMillis(attempt)) { retryNow.receive() }
                }
            }
        }
    }

    fun retryConnection() {
        retryNow.trySend(Unit)
    }

    suspend fun configure(origin: String): DiscoveryResult {
        val result = discovery.discover(origin)
        if (result !is DiscoveryResult.Compatible) return result
        val changing = mutableState.value as? SessionState.ChangingInstance
        val same = saved.apiBase() == result.apiBase
        if (changing != null && same) {
            mutableState.value = changing.previous
            return result
        }
        if (!same) forgetAccounts()
        saved.put(result.apiBase, result.instance)
        val built = activate(credentials("", result.apiBase), result.apiBase, result.instance)
        mutableState.value = SessionState.SignedOut(built)
        return result
    }

    suspend fun inspectCertificate(origin: String): CertificateInfo? {
        val url = InstanceDiscovery.normalize(origin) ?: return null
        return certificateProbe.fetch(url)
    }

    fun trustCertificate(info: CertificateInfo) {
        val pin = TlsPin(info.host, info.sha256)
        saved.putPin(pin)
        pinTrust.update(pin)
    }

    fun trustedCertificate(): TlsPin? = pinTrust.pin()

    suspend fun forgetCertificate() {
        saved.clearPin()
        pinTrust.update(null)
        changeInstance()
    }

    suspend fun login(email: String, password: String) = authenticate { it.auth.login(email, password) }

    suspend fun register(email: String, password: String, name: String) =
        authenticate { it.auth.register(email, password, name) }

    suspend fun guest() = authenticate { it.auth.guest() }

    suspend fun signInWithDevice(accessToken: String) = authenticate { accessToken }

    // Only the account in use leaves this TV; the others stay signed in and are offered next.
    suspend fun signOut() {
        val leaving = account ?: return
        val current = backend ?: return
        try {
            current.auth.logout()
        } catch (_: ApiException) {
        }
        leaving.forgetAll()
        accounts.remove(leaving.slot)
        if (accounts.all.value.isEmpty()) {
            mutableState.value = SessionState.SignedOut(current)
        } else {
            askAgain()
        }
    }

    // Whoever comes next says who they are, with no app of someone else below.
    fun askAgain() {
        val current = backend ?: return
        backend = null
        mutableState.value = SessionState.Choosing(current.apiBase, currentSlot = null, previous = null)
    }

    // Opens the setup screen without forgetting the current server: cancelling returns to it as it was.
    fun startInstanceChange() {
        val current = mutableState.value
        if (current !is SessionState.ChangingInstance) mutableState.value = SessionState.ChangingInstance(current)
    }

    fun cancelInstanceChange() {
        val changing = mutableState.value as? SessionState.ChangingInstance ?: return
        mutableState.value = changing.previous
    }

    suspend fun changeInstance() {
        forgetAccounts()
        saved.clear()
        mutableState.value = SessionState.Unconfigured
    }

    fun startAccountChoice() {
        val signedIn = mutableState.value as? SessionState.SignedIn ?: return
        mutableState.value = SessionState.Choosing(signedIn.backend.apiBase, account?.slot, signedIn)
    }

    fun cancelAccountChoice() {
        val choosing = mutableState.value as? SessionState.Choosing ?: return
        mutableState.value = choosing.previous ?: return
    }

    suspend fun chooseAccount(slot: String) {
        val choosing = mutableState.value as? SessionState.Choosing ?: return
        val previous = choosing.previous
        if (previous != null && slot == choosing.currentSlot) {
            mutableState.value = previous
            return
        }
        val instance = saved.instance() ?: return
        withContext(Dispatchers.IO) { enter(slot, choosing.apiBase, instance) }
    }

    fun startAdding() {
        val choosing = mutableState.value as? SessionState.Choosing ?: return
        val instance = saved.instance() ?: return
        val adding = credentials(accounts.newSlot(), choosing.apiBase)
        mutableState.value =
            SessionState.Adding(Backend.of(choosing.apiBase, instance, adding, pinTrust), adding.slot, choosing)
    }

    fun cancelAdding() {
        val adding = mutableState.value as? SessionState.Adding ?: return
        mutableState.value = adding.choosing
    }

    fun nameAccount(name: String) {
        account?.let { accounts.rename(it.slot, name) }
    }

    private suspend fun authenticate(obtain: suspend (Backend) -> String) {
        val adding = mutableState.value as? SessionState.Adding
        val built = adding?.backend ?: backend ?: error("Instance not configured")
        val target = adding?.let { credentials(it.slot, built.apiBase) } ?: account ?: error("Instance not configured")
        target.store(obtain(built))
        val profile = try {
            built.api.me()
        } catch (failure: ApiException) {
            if (adding != null) target.forgetAll()
            throw failure
        }
        if (adding != null && mutableState.value !== adding) return target.forgetAll()
        accounts.all.value.filter { it.id == profile.id && it.slot != target.slot }.forEach { twin ->
            credentials(twin.slot, built.apiBase).forgetAll()
            accounts.remove(twin.slot)
        }
        account = target
        backend = built
        target.profile.put(profile)
        accounts.remember(target.slot, profile)
        mutableState.value = SessionState.SignedIn(built, profile)
    }

    private fun credentials(slot: String, apiBase: HttpUrl): AccountCredentials =
        credentials.getOrPut(slot) { AccountCredentials(slot, store, pinTrust, apiBase, ::rejected) }

    private fun activate(entering: AccountCredentials, apiBase: HttpUrl, instance: InstanceDto): Backend {
        val built = Backend.of(apiBase, instance, entering, pinTrust)
        account = entering
        backend = built
        return built
    }

    private fun signedIn(built: Backend, of: AccountCredentials, profile: UserProfileDto) {
        of.profile.put(profile)
        accounts.remember(of.slot, profile)
        show(built, SessionState.SignedIn(built, profile))
    }

    private fun rejected(who: AccountCredentials) {
        who.forgetSession()
        val current = backend ?: return
        if (who === account) show(current, SessionState.SignedOut(current, SignOutReason.Expired))
    }

    private fun show(of: Backend, next: SessionState) {
        mutableState.update { if (backend === of) it.withApp(next) else it }
    }

    private fun forgetAccounts() {
        saved.apiBase()?.let { apiBase ->
            (accounts.all.value.map { it.slot } + "").distinct().forEach { credentials(it, apiBase).forgetAll() }
        }
        accounts.clear()
        credentials.clear()
        account = null
        backend = null
    }
}
