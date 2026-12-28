package video.typetype.tv.data.session

import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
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
) : AccessTokens, TokenRefresher {
    private val secrets: SecretStore = if (slot.isEmpty()) store else SlotStore(store, slot)
    private val token = AtomicReference<String?>(null)
    private val loaded = AtomicBoolean(false)
    private val refreshLock = Any()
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
        val request = Request.Builder()
            .url(apiBase.resolve("auth/refresh") ?: return null)
            .post("{}".toRequestBody(JSON))
            .build()
        var rejected = false
        val fresh = try {
            plainHttp.newCall(request).execute().use { response ->
                rejected = response.code == 401 || response.code == 403
                if (!response.isSuccessful) return@use null
                ApiJson.instance.decodeFromString(SessionResponse.serializer(), response.body.string()).accessToken
            }
        } catch (_: IOException) {
            null
        }
        if (fresh != null) store(fresh) else if (rejected) onRejected(this)
        fresh
    }

    private companion object {
        const val KEY_ACCESS = "access_token"
        val JSON = "application/json".toMediaType()
    }
}

private class SlotStore(private val store: SecretStore, private val slot: String) : SecretStore {
    override fun get(key: String): String? = store.get("$slot.$key")

    override fun put(key: String, value: String) = store.put("$slot.$key", value)

    override fun remove(key: String) = store.remove("$slot.$key")
}
