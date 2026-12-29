package video.typetype.tv.data.device

import video.typetype.tv.data.SettingItem
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.data.remote.TextProvider
import video.typetype.tv.data.session.KnownAccounts
import video.typetype.tv.resources.R

// Who shares this TV. It completes the account's own section, which only knows about one account.
class AccountSettings(private val store: DeviceStore, private val accounts: KnownAccounts) : DeviceSection {
    val askAtLaunch: Boolean get() = store.flag(ASK, true)

    override fun addTo(groups: List<SettingsGroup>, texts: TextProvider): List<SettingsGroup> =
        groups.map { if (it.id == GROUP) it.copy(items = completed(it.items, texts)) else it }

    override fun update(id: String, value: String): Boolean {
        if (id != ASK) return false
        store.putFlag(id, value.toBoolean())
        return true
    }

    private fun completed(items: List<SettingItem>, texts: TextProvider): List<SettingItem> = buildList {
        val shared = accounts.all.value.size > 1
        add(SettingItem.Action(SWITCH, R.string.settings_switch_account, R.string.settings_switch_account_summary))
        if (shared) {
            add(SettingItem.Toggle(ASK, R.string.settings_ask_who_watches, R.string.settings_ask_who_watches_summary, askAtLaunch))
        }
        addAll(items.map { if (shared && it.id == SIGN_OUT) removal(texts) else it })
    }

    private fun removal(texts: TextProvider): SettingItem {
        val current = accounts.all.value.firstOrNull { it.slot == accounts.lastSlot }
        val name = current?.name?.takeUnless { current.guest }
            ?: texts.text(if (current?.guest == true) R.string.settings_guest else R.string.who_watches_unnamed)
        return SettingItem.Action(SIGN_OUT, R.string.settings_remove_person, R.string.settings_remove_person_summary, name)
    }

    companion object {
        const val SWITCH = "switch-account"
        private const val GROUP = "account"
        private const val SIGN_OUT = "sign-out"
        private const val ASK = "ask-who-watches"
    }
}
