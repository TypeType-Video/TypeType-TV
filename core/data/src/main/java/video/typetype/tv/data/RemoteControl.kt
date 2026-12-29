package video.typetype.tv.data

sealed interface RemoteCommand {
    data object Play : RemoteCommand
    data object Pause : RemoteCommand
    data object Wake : RemoteCommand
    data class Seek(val positionMs: Long) : RemoteCommand
    data class Skip(val deltaMs: Long) : RemoteCommand
    data class Open(val url: String, val positionMs: Long? = null) : RemoteCommand
    data class Press(val key: RemoteKey) : RemoteCommand
    data class Type(val text: String) : RemoteCommand
    data class Rename(val name: String) : RemoteCommand
    data class Queue(val video: Video, val next: Boolean) : RemoteCommand
}

enum class RemoteKey(val wire: String) {
    Up("up"),
    Down("down"),
    Left("left"),
    Right("right"),
    Ok("ok"),
    Back("back"),
    Home("home"),
    VolumeUp("volume_up"),
    VolumeDown("volume_down"),
    Mute("mute"),
}

enum class RemoteLinkStatus { Off, Connecting, Connected, Unsupported, Refused }

enum class RemoteScreen(val wire: String) {
    Home("home"),
    Browse("browse"),
    Search("search"),
    Detail("detail"),
    Player("player"),
    Settings("settings"),
    Screensaver("screensaver"),

    // The app is closed; a video sent to this TV starts it.
    Standby("standby"),
}

data class RemoteVideo(val url: String, val title: String, val channel: String, val thumbnailUrl: String?)

data class RemoteTvState(
    val name: String,
    val screen: RemoteScreen,
    val video: RemoteVideo? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val playing: Boolean = false,
)
