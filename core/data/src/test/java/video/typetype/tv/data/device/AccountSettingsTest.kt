package video.typetype.tv.data.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.SettingItem
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.data.dto.UserProfileDto
import video.typetype.tv.data.net.InMemorySecretStore
import video.typetype.tv.data.remote.TextProvider
import video.typetype.tv.data.session.KnownAccounts
import video.typetype.tv.resources.R

class AccountSettingsTest {
    private val accounts = KnownAccounts(InMemorySecretStore())
    private val settings = AccountSettings(MemoryDeviceStore(), accounts)
    private val texts = object : TextProvider {
        override fun text(id: Int) = "text-$id"
    }
    private val signOut = SettingItem.Action("sign-out", R.string.settings_sign_out, R.string.settings_sign_out_summary)
    private val other = SettingsGroup("about", R.string.settings_group_about, listOf(signOut))

    private fun signIn(name: String) = accounts.remember(accounts.newSlot(), UserProfileDto(id = name, publicUsername = name))

    private fun items(): List<SettingItem> {
        val groups = settings.addTo(listOf(SettingsGroup("account", R.string.settings_group_account, listOf(signOut)), other), texts)
        assertEquals(other, groups.last())
        return groups.first().items
    }

    @Test
    fun someoneAloneCanAddAnotherPersonAndSignsOutAsBefore() {
        signIn("lea")
        assertEquals(listOf(AccountSettings.SWITCH, "sign-out"), items().map { it.id })
        assertEquals(signOut, items().last())
    }

    @Test
    fun onASharedTvSigningOutSaysWhoIsRemoved() {
        signIn("lea")
        signIn("tom")
        assertEquals(listOf(AccountSettings.SWITCH, "ask-who-watches", "sign-out"), items().map { it.id })
        assertEquals("tom", (items().last() as SettingItem.Action).titleArg)
    }

    @Test
    fun theQuestionAtLaunchCanBeTurnedOff() {
        assertTrue(settings.askAtLaunch)
        assertTrue(settings.update("ask-who-watches", "false"))
        assertFalse(settings.askAtLaunch)
        assertFalse(settings.update("something-else", "true"))
    }
}
