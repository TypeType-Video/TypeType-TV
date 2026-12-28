package video.typetype.tv.data.device

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import video.typetype.tv.data.RemoteLinkStatus
import video.typetype.tv.data.SettingItem
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.data.remote.TextProvider
import video.typetype.tv.resources.R
import java.util.UUID

class RemoteIdentity(
    private val store: DeviceStore,
    private val defaultName: () -> String,
) : DeviceSection {
    val deviceId: String = store.text(DEVICE_ID, "").ifEmpty {
        "tv-${UUID.randomUUID()}".also { store.putText(DEVICE_ID, it) }
    }

    private val state = MutableStateFlow(store.text(NAME, "").ifBlank { defaultName().take(MAX_NAME) })
    val name: StateFlow<String> = state.asStateFlow()

    // The link of the account in use. Each has its own status: one that ends late must not hide that the next is connected.
    @Volatile
    var link: StateFlow<RemoteLinkStatus>? = null

    fun rename(name: String) {
        val clean = name.split(Regex("\\s+")).filter(String::isNotEmpty).joinToString(" ").take(MAX_NAME)
        if (clean.isEmpty()) return
        store.putText(NAME, clean)
        state.value = clean
    }

    override fun addTo(groups: List<SettingsGroup>, texts: TextProvider): List<SettingsGroup> = groups.insertBefore(
        BEFORE_GROUP,
        SettingsGroup(
            id = GROUP,
            titleRes = R.string.settings_group_remote,
            items = listOf(
                SettingItem.Text(NAME, R.string.settings_remote_name, state.value, MAX_NAME),
                SettingItem.Info(STATUS, R.string.settings_remote_status, texts.text((link?.value ?: RemoteLinkStatus.Off).label())),
                SettingItem.Guide(
                    HOW,
                    R.string.settings_remote_how,
                    R.string.settings_remote_how_summary,
                    texts.text(R.string.settings_remote_how_steps, state.value),
                ),
            ),
        ),
    )

    override fun update(id: String, value: String): Boolean {
        if (id != NAME) return false
        rename(value)
        return true
    }

    private companion object {
        const val GROUP = "remote"
        const val BEFORE_GROUP = "account"
        const val HOW = "remote-how"
        const val STATUS = "remote-status"
        const val DEVICE_ID = "remote-device-id"
        const val NAME = "remote-name"
        const val MAX_NAME = 40
    }
}

private fun RemoteLinkStatus.label(): Int = when (this) {
    RemoteLinkStatus.Off -> R.string.settings_remote_status_off
    RemoteLinkStatus.Connecting -> R.string.settings_remote_status_connecting
    RemoteLinkStatus.Connected -> R.string.settings_remote_status_connected
    RemoteLinkStatus.Unsupported -> R.string.settings_remote_status_unsupported
    RemoteLinkStatus.Refused -> R.string.settings_remote_status_refused
}
