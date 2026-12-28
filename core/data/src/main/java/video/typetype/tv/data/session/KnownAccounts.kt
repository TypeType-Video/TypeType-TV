package video.typetype.tv.data.session

import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import video.typetype.tv.data.dto.UserProfileDto
import video.typetype.tv.data.net.ApiJson
import video.typetype.tv.data.net.SecretStore

@Serializable
data class KnownAccount(
    val slot: String,
    val id: String,
    val name: String? = null,
    val avatarUrl: String? = null,
) {
    val guest: Boolean get() = id.startsWith("guest")
}

// The accounts signed in on this TV. The first one keeps the unnamed slot the app has always used, so an update finds
// its session where it was.
class KnownAccounts(private val store: SecretStore) {
    private val state = MutableStateFlow<List<KnownAccount>>(emptyList())
    val all: StateFlow<List<KnownAccount>> = state.asStateFlow()

    val lastSlot: String get() = store.get(KEY_LAST).orEmpty()

    fun load() {
        val raw = store.get(KEY_ACCOUNTS) ?: return
        state.value = runCatching { ApiJson.instance.decodeFromString(SERIALIZER, raw) }.getOrDefault(emptyList())
    }

    fun newSlot(): String =
        if (state.value.none { it.slot.isEmpty() }) "" else UUID.randomUUID().toString().take(SLOT_LENGTH)

    @Synchronized
    fun remember(slot: String, profile: UserProfileDto) {
        val before = state.value.firstOrNull { it.slot == slot }
        val name = profile.publicUsername ?: before?.name?.takeIf { before.id == profile.id }
        val account = KnownAccount(slot, profile.id, name, profile.avatarUrl)
        write(if (before == null) state.value + account else state.value.map { if (it.slot == slot) account else it })
        if (lastSlot != slot) store.put(KEY_LAST, slot)
    }

    @Synchronized
    fun rename(slot: String, name: String) {
        write(state.value.map { if (it.slot == slot) it.copy(name = name) else it })
    }

    @Synchronized
    fun remove(slot: String) = write(state.value.filterNot { it.slot == slot })

    @Synchronized
    fun clear() {
        write(emptyList())
        store.remove(KEY_LAST)
    }

    private fun write(accounts: List<KnownAccount>) {
        if (accounts == state.value) return
        state.value = accounts
        store.put(KEY_ACCOUNTS, ApiJson.instance.encodeToString(SERIALIZER, accounts))
    }

    private companion object {
        const val KEY_ACCOUNTS = "accounts"
        const val KEY_LAST = "last_account"
        const val SLOT_LENGTH = 8
        val SERIALIZER = ListSerializer(KnownAccount.serializer())
    }
}
