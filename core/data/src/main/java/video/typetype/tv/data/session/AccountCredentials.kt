package video.typetype.tv.data.session

import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import video.typetype.tv.data.dto.SessionResponse
import video.typetype.tv.data.net.AccessTokens
import video.typetype.tv.data.net.ApiJson
import video.typetype.tv.data.net.HttpClients
import video.typetype.tv.data.net.RefreshCookieJar
import video.typetype.tv.data.net.SecretStore
import video.typetype.tv.data.net.TokenRefresher
import video.typetype.tv.data.net.tls.PinTrust

// What one account needs to talk to the server. Each account on this TV has its own, so a request still running when
// someone else takes the remote ends with the account it started with.
class AccountCredentials(
    val slot: String,
    store: SecretStore,
    pinTrust: PinTrust,
    private val apiBase: HttpUrl,
    private val onRejected: (AccountCredentials) -> Unit,
    private val time: TimeSource = TimeSource.Monotonic,
) : AccessTokens, TokenRefresher {
    private val secrets: SecretStore = if (slot.isEmpty()) store else SlotStore(store, slot)
    private val token = AtomicReference<String?>(null)
    private val loaded = AtomicBoolean(false)
    private val refreshLock = Any()
    private var failedAt: TimeMark? = null
    val cookieJar = RefreshCookieJar(secrets)
    val plainHttp = HttpClients.plain(cookieJar, pinTrust)
    val profile = ProfileCache(secrets)

    override fun current(): String? = token.get()

    fun load(): String? {
        if (loaded.compareAndSet(false, true)) token.compareAndSet(null, secrets.get(KEY_ACCESS))
        return token.get()
    }

    fun store(value: String) {
        loaded.set(true)
        token.set(value)
        secrets.put(KEY_ACCESS, value)
    }

    fun forgetSession() {
        token.set(null)
        secrets.remove(KEY_ACCESS)
        profile.clear()
    }

    fun forgetAll() {
        forgetSession()
        cookieJar.clear()
    }

    override fun refreshBlocking(failedToken: String?): String? = synchronized(refreshLock) {
        val existing = token.get()
        if (existing != null && existing != failedToken) return existing
        // Every request of a screen comes here while the token is out of date: during an outage, only one asks.
        if (failedAt?.let { it.elapsedNow() < RENEWAL_PAUSE } == true) throw IOException("The session could not be renewed")
        val url = apiBase.resolve("auth/refresh") ?: return null
        val fresh = try {
            renew(url)
        } catch (failure: IOException) {
            failedAt = time.markNow()
            throw failure
        }
        failedAt = null
        if (fresh != null) store(fresh) else onRejected(this)
        fresh
    }

    private fun renew(url: HttpUrl): String? {
        val request = Request.Builder().url(url).post("{}".toRequestBody(JSON)).build()
        return plainHttp.newCall(request).execute().use { response ->
            // Only the server says a session is over, and it says so with a 401. Anything else is an outage or a firewall.
            if (response.code == 401) return@use null
            if (!response.isSuccessful) throw IOException("The session could not be renewed: HTTP ${response.code}")
            try {
                ApiJson.instance.decodeFromString(SessionResponse.serializer(), response.body.string()).accessToken
            } catch (failure: SerializationException) {
                throw IOException("The session could not be renewed", failure)
            }
        }
    }

    private companion object {
        const val KEY_ACCESS = "access_token"
        val RENEWAL_PAUSE = 5.seconds
        val JSON = "application/json".toMediaType()
    }
}

private class SlotStore(private val store: SecretStore, private val slot: String) : SecretStore {
    override fun get(key: String): String? = store.get("$slot.$key")

    override fun put(key: String, value: String) = store.put("$slot.$key", value)

    override fun remove(key: String) = store.remove("$slot.$key")
}
