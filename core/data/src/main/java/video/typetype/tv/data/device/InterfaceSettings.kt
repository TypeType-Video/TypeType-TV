package video.typetype.tv.data.device

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import video.typetype.tv.data.SettingItem
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.data.remote.TextProvider
import video.typetype.tv.resources.R

enum class SearchKeyboardChoice(val wire: String) { TypeType("typetype"), System("system") }

// The keyboard is a matter of the remote and the TV in the room, so the choice belongs to the box.
class InterfaceSettings(private val store: DeviceStore) : DeviceSection {
    private val state = MutableStateFlow(read())
    val searchKeyboard: StateFlow<SearchKeyboardChoice> = state.asStateFlow()

    override fun addTo(groups: List<SettingsGroup>, texts: TextProvider): List<SettingsGroup> =
        groups.insertBefore(BEFORE_GROUP, group(texts))

    override fun update(id: String, value: String): Boolean {
        if (id != SEARCH_KEYBOARD || SearchKeyboardChoice.entries.none { it.wire == value }) return false
        store.putText(id, value)
        state.value = read()
        return true
    }

    private fun group(texts: TextProvider) = SettingsGroup(
        id = GROUP,
        titleRes = R.string.settings_group_interface,
        items = listOf(
            SettingItem.Choice(
                id = SEARCH_KEYBOARD,
                titleRes = R.string.settings_search_keyboard,
                options = listOf(R.string.settings_search_keyboard_typetype, R.string.settings_search_keyboard_system).map(texts::text),
                defaultIndex = state.value.ordinal,
                wireValues = SearchKeyboardChoice.entries.map { it.wire },
                summaryRes = R.string.settings_search_keyboard_summary,
            ),
        ),
    )

    private fun read(): SearchKeyboardChoice =
        store.text(SEARCH_KEYBOARD, SearchKeyboardChoice.TypeType.wire).let { wire ->
            SearchKeyboardChoice.entries.firstOrNull { it.wire == wire } ?: SearchKeyboardChoice.TypeType
        }

    private companion object {
        const val GROUP = "interface"
        const val BEFORE_GROUP = "performance"
        const val SEARCH_KEYBOARD = "search-keyboard"
    }
}
