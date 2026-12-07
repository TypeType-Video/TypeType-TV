package video.typetype.tv.data

// A service the viewer can search: one built into TypeType, or one a plugin added on this server.
sealed interface VideoService {
    val serviceId: Int
}

data class PluginService(override val serviceId: Int, val name: String) : VideoService {
    companion object {
        // The server numbers plugin services from here, after every service it knows.
        const val FIRST_ID = 1000
    }
}
