package video.typetype.tv.data.remote

import video.typetype.tv.data.PluginService
import video.typetype.tv.data.api.TypeTypeApi
import video.typetype.tv.data.dto.ServiceDto

// The services plugins add on this server. An admin installs plugins rarely, so the list is read once per session.
class PluginServices(private val api: TypeTypeApi) {
    @Volatile
    private var searchable: List<PluginService>? = null

    suspend fun searchable(): List<PluginService> = searchable ?: api.services().searchablePlugins().also { searchable = it }
}

internal fun List<ServiceDto>.searchablePlugins(): List<PluginService> =
    filter { it.kind == "plugin" && it.available && "search" in it.capabilities }.map { PluginService(it.id, it.name) }
