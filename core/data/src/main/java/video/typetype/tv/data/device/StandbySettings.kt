package video.typetype.tv.data.device

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import video.typetype.tv.data.SettingItem
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.data.remote.TextProvider
import video.typetype.tv.resources.R

// Whether a phone or a browser may start the app on this TV. It completes the phone remote section.
class StandbySettings(private val store: DeviceStore, private val allowed: () -> Boolean) : DeviceSection {
    private val state = MutableStateFlow(read())
    val current: StateFlow<Boolean> = state.asStateFlow()

    // The permission is given and taken away in Android's own settings.
    fun refresh() {
        state.value = read()
    }

    override fun addTo(groups: List<SettingsGroup>, texts: TextProvider): List<SettingsGroup> {
        refresh()
        val toggle = SettingItem.Toggle(
            ID,
            R.string.settings_standby,
            R.string.settings_standby_summary,
            state.value,
            R.string.settings_standby_permission.takeUnless { allowed() },
        )
        return groups.map { if (it.id == GROUP) it.copy(items = it.items.take(1) + toggle + it.items.drop(1)) else it }
    }

    override fun update(id: String, value: String): Boolean {
        if (id != ID) return false
        store.putFlag(ID, value.toBoolean())
        refresh()
        return true
    }

    private fun read(): Boolean = store.flag(ID, false) && allowed()

    companion object {
        const val ID = "remote-standby"
        private const val GROUP = "remote"
    }
}
