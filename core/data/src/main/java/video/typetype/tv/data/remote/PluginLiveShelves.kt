package video.typetype.tv.data.remote

import video.typetype.tv.data.PluginService
import video.typetype.tv.data.Shelf
import video.typetype.tv.data.api.TypeTypeApi
import video.typetype.tv.resources.R

// One row of the Live tab for each plugin service. Plugins have no call of their own for lives, so the row keeps the
// lives of the trending page; a plugin whose trending page has none gets no row.
internal class PluginLiveShelves(
    private val api: TypeTypeApi,
    private val services: suspend () -> List<PluginService>,
    private val filter: ContentFilter,
    private val branding: DeArrowBranding,
    private val texts: TextProvider,
) {
    suspend fun load(id: String): Shelf? {
        // A row of Twitch does not wait for the list of plugins, nor fail with it.
        if (!id.startsWith(PluginService.LIVE_SHELF_PREFIX)) return null
        val plugin = services().firstOrNull { it.liveShelfId == id } ?: return null
        val lives = api.trending(plugin).mapNotNull { it.toVideo() }.filter { it.isLive }
        val kept = filter.blocked().filter(lives).take(ROW_LIMIT)
        if (kept.isEmpty()) return null
        return Shelf(id, texts.text(R.string.shelf_live_service, plugin.name), branding.apply(kept))
    }

    private companion object {
        const val ROW_LIMIT = 20
    }
}
