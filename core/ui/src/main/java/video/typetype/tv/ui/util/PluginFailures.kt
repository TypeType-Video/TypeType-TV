package video.typetype.tv.ui.util

import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.resources.R

// Plugin failures carry the plugin that answered, so the message names who is at fault: the plugin or the site it
// reads, never TypeType.
fun describePluginFailure(details: ApiFailure): UiMessage? {
    val plugin = details.plugin ?: return null
    val text = when (details.code) {
        "plugin_timeout" -> R.string.plugin_error_timeout
        "plugin_error", "plugin_invalid_output" -> R.string.plugin_error_failed
        "plugin_disabled" -> R.string.plugin_error_paused
        "plugin_bad_input" -> R.string.plugin_error_bad_input
        "plugin_unsupported" -> R.string.plugin_error_unsupported
        "upstream_unavailable" -> R.string.plugin_error_upstream_unavailable
        "upstream_not_found" -> R.string.plugin_error_upstream_not_found
        "upstream_blocked" -> R.string.plugin_error_upstream_blocked
        else -> return null
    }
    return UiMessage(text, details.requestId, args = listOf(plugin))
}
