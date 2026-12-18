package video.typetype.tv.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class ServiceDto(
    val id: Int,
    val name: String = "",
    val kind: String = "",
    val capabilities: List<String> = emptyList(),
    val available: Boolean = false,
    val urlHosts: List<String> = emptyList(),
    val icon: String? = null,
)
