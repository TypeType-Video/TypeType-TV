package video.typetype.tv.data.device

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import video.typetype.tv.data.VideoService

// The services the Live tab shows, chosen from the tab itself and kept on this TV, apart from the home's choice. The
// ones left out are kept rather than the ones shown, so a newly installed plugin starts out shown.
class LiveServices(private val store: DeviceStore) {
    private val availableState = MutableStateFlow<List<VideoService>>(emptyList())
    val available: StateFlow<List<VideoService>> = availableState.asStateFlow()

    private val state = MutableStateFlow<Set<VideoService>>(emptySet())
    val current: StateFlow<Set<VideoService>> = state.asStateFlow()

    fun offer(services: List<VideoService>) {
        availableState.value = services
        val hidden = hiddenIds()
        state.value = services.filter { it.serviceId !in hidden }.ifEmpty { services }.toSet()
    }

    // Returns false when the toggle would leave no service, and keeps the choice as it is.
    fun toggle(service: VideoService): Boolean {
        if (service !in availableState.value) return false
        val next = if (service in state.value) state.value - service else state.value + service
        if (next.isEmpty()) return false
        // The services of another instance keep their place in the list.
        val offered = availableState.value.map { it.serviceId }.toSet()
        val hidden = (hiddenIds() - offered) + (offered - next.map { it.serviceId }.toSet())
        store.putText(HIDDEN_KEY, hidden.joinToString(SEPARATOR))
        state.value = next
        return true
    }

    private fun hiddenIds(): Set<Int> = store.text(HIDDEN_KEY, "").split(SEPARATOR).mapNotNull { it.toIntOrNull() }.toSet()

    private companion object {
        const val HIDDEN_KEY = "live-services-hidden"
        const val SEPARATOR = ","
    }
}
