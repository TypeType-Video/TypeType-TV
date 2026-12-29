package video.typetype.tv.data

object SettingActions {
    private const val UNBLOCK_PREFIX = "unblock:"
    const val TWITCH_LINK = "twitch-link"
    const val TWITCH_UNLINK = "twitch-unlink"

    private val HOME = setOf("show-continue", "show-recommendations", "show-music", "show-shorts")

    fun changesHome(settingId: String): Boolean = settingId in HOME

    fun unblockId(channelUrl: String): String = "$UNBLOCK_PREFIX$channelUrl"

    fun unblockedChannel(actionId: String): String? = actionId.removePrefix(UNBLOCK_PREFIX).takeIf { actionId.startsWith(UNBLOCK_PREFIX) }
}
