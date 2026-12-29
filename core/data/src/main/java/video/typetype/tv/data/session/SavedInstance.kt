package video.typetype.tv.data.session

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import video.typetype.tv.data.dto.InstanceDto
import video.typetype.tv.data.net.ApiJson
import video.typetype.tv.data.net.SecretStore
import video.typetype.tv.data.net.tls.TlsPin

internal class SavedInstance(private val store: SecretStore) {
    fun apiBase(): HttpUrl? = store.get(KEY_API_BASE)?.toHttpUrl()

    fun instance(): InstanceDto? = store.get(KEY_INSTANCE)?.let { raw ->
        runCatching { ApiJson.instance.decodeFromString(InstanceDto.serializer(), raw) }.getOrNull()
    }

    fun put(apiBase: HttpUrl, instance: InstanceDto) {
        store.put(KEY_API_BASE, apiBase.toString())
        store.put(KEY_INSTANCE, ApiJson.instance.encodeToString(InstanceDto.serializer(), instance))
    }

    fun clear() {
        store.remove(KEY_API_BASE)
        store.remove(KEY_INSTANCE)
    }

    fun pin(): TlsPin? {
        val raw = store.get(KEY_TLS_PIN) ?: return null
        val host = raw.substringBefore('|')
        val sha = raw.substringAfter('|', "")
        return if (host.isNotBlank() && sha.isNotBlank()) TlsPin(host, sha) else null
    }

    fun putPin(pin: TlsPin) = store.put(KEY_TLS_PIN, "${pin.host}|${pin.sha256}")

    fun clearPin() = store.remove(KEY_TLS_PIN)

    private companion object {
        const val KEY_API_BASE = "api_base"
        const val KEY_INSTANCE = "instance"
        const val KEY_TLS_PIN = "tls_pin"
    }
}
