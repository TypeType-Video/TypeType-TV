package video.typetype.tv.data.device

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import video.typetype.tv.data.SettingItem
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.data.remote.TextProvider
import video.typetype.tv.resources.R
import java.util.UUID

// How the phones of the account know this TV: an id made once for the box, and a name that starts as the box's own
// name and is changed from the phone.
class RemoteIdentity(private val store: DeviceStore, private val defaultName: () -> String) : DeviceSection {
    val deviceId: String = store.text(DEVICE_ID, "").ifEmpty {
        "tv-${UUID.randomUUID()}".also { store.putText(DEVICE_ID, it) }
    }

    private val state = MutableStateFlow(store.text(NAME, "").ifBlank { defaultName().take(MAX_NAME) })
    val name: StateFlow<String> = state.asStateFlow()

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
                SettingItem.Info(NAME, R.string.settings_remote_name, state.value),
                SettingItem.Info(HOW, R.string.settings_remote_how, texts.text(R.string.settings_remote_how_value)),
            ),
        ),
    )

    override fun update(id: String, value: String): Boolean = false

    private companion object {
        const val GROUP = "remote"
        const val BEFORE_GROUP = "account"
        const val HOW = "remote-how"
        const val DEVICE_ID = "remote-device-id"
        const val NAME = "remote-name"
        const val MAX_NAME = 40
    }
}
