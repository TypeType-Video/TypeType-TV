package video.typetype.tv.data.device

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.PluginService
import video.typetype.tv.data.VideoService

// The services the home shows, chosen from the home itself and kept on this TV. One of them always stays: a home
// with none would have nothing to load. Newly installed plugins default to shown until the viewer hides them.
class HomeServices(private val store: DeviceStore) {
    private val availableState = MutableStateFlow<List<VideoService>>(ContentSource.extractors)
    val available: StateFlow<List<VideoService>> = availableState.asStateFlow()

    private val state = MutableStateFlow(read(emptyList()))
    val current: StateFlow<Set<VideoService>> = state.asStateFlow()

    fun offer(plugins: List<PluginService>) {
        val nextAvailable: List<VideoService> = ContentSource.extractors + plugins
        availableState.value = nextAvailable
        state.value = read(plugins)
    }

    // Returns false when the toggle would leave no service, and keeps the choice as it is.
    fun toggle(source: VideoService): Boolean {
        if (source !in availableState.value) return false
        val next = if (source in state.value) state.value - source else state.value + source
        if (next.isEmpty()) return false
        val builtIns = ContentSource.extractors.filter { it in next }
        store.putText(KEY, if (builtIns.isEmpty()) NONE else builtIns.joinToString(SEPARATOR) { it.name })
        if (source is PluginService) {
            val hidden = if (source in next) hiddenPluginIds() - source.serviceId
            else hiddenPluginIds() + source.serviceId
            store.putText(HIDDEN_PLUGINS_KEY, hidden.joinToString(SEPARATOR))
        }
        state.value = next
        return true
    }

    private fun read(plugins: List<PluginService>): Set<VideoService> {
        val raw = store.text(KEY, "")
        val builtIns: Set<VideoService> = if (raw == NONE) {
            emptySet()
        } else {
            val saved = raw.split(SEPARATOR).mapNotNull { name ->
                ContentSource.extractors.firstOrNull { it.name == name }
            }.toSet()
            saved.ifEmpty { ContentSource.extractors.toSet() }
        }
        val hiddenPlugins = hiddenPluginIds()
        val shownPlugins = plugins.filter { it.serviceId !in hiddenPlugins }
        return (builtIns + shownPlugins).ifEmpty { ContentSource.extractors.toSet() }
    }

    private fun hiddenPluginIds(): Set<Int> = store.text(HIDDEN_PLUGINS_KEY, "")
        .split(SEPARATOR)
        .mapNotNull { it.toIntOrNull() }
        .toSet()

    private companion object {
        const val KEY = "home-services"
        const val HIDDEN_PLUGINS_KEY = "home-plugins-hidden"
        const val NONE = "-"
        const val SEPARATOR = ","
    }
}
