package video.typetype.tv.ui.detail

class DetailActions(
    val failed: Boolean,
    val onWatchLater: (Boolean) -> Unit,
    val onLike: (Boolean) -> Unit,
    val onDislike: (Boolean) -> Unit,
    val onSubscribe: (Boolean) -> Unit,
    val onOpenChannel: () -> Unit,
    val onOpenPlaylists: () -> Unit,
    val onStartOver: () -> Unit = {},
    val onRestart: () -> Unit = {},
)
