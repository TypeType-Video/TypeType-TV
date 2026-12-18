package video.typetype.tv.data.remote

import video.typetype.tv.data.PluginService
import video.typetype.tv.data.api.TypeTypeApi
import video.typetype.tv.data.dto.ServiceDto

// The services plugins add on this server. An admin installs plugins rarely, so the list is read once per session.
class PluginServices(private val api: TypeTypeApi) {
    @Volatile
    private var cached: List<ServiceDto>? = null

    suspend fun searchable(): List<PluginService> = all().searchablePlugins()

    suspend fun home(): List<PluginService> = all().homePlugins()

    private suspend fun all(): List<ServiceDto> = cached ?: api.services().also { cached = it }
}

internal fun List<ServiceDto>.searchablePlugins(): List<PluginService> =
    filter { it.kind == "plugin" && it.available && "search" in it.capabilities }.map { it.toPluginService() }

internal fun List<ServiceDto>.homePlugins(): List<PluginService> =
    filter { it.kind == "plugin" && it.available && "trending" in it.capabilities }.map { it.toPluginService() }

private fun ServiceDto.toPluginService() = PluginService(id, name, urlHosts, icon?.takeIf { it.isNotBlank() })
