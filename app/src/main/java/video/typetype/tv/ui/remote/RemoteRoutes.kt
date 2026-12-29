package video.typetype.tv.ui.remote

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import video.typetype.tv.data.LinkTarget
import video.typetype.tv.data.PastedLinks
import video.typetype.tv.data.RemoteScreen
import video.typetype.tv.data.Video
import video.typetype.tv.navigation.MockNavigator
import video.typetype.tv.navigation.Route
import video.typetype.tv.ui.search.SearchSession

class RemoteRoutes(val queue: WatchQueue = WatchQueue()) {
    private var navigator by mutableStateOf<MockNavigator?>(null)
    private var search: SearchSession? = null

    val ready: Boolean get() = navigator != null

    val screen: RemoteScreen get() = navigator?.current?.remoteScreen() ?: RemoteScreen.Home

    fun home() {
        navigator?.selectTab(Route.Home)
    }

    fun search(text: String) {
        val target = navigator ?: return
        target.selectTab(Route.Search)
        search?.query = text
    }

    // A phone can send a link instead of words: it opens its page. Phones send words while they are typed, so a bare
    // video id such as sm9 stays a search here.
    suspend fun receive(text: String, followShortLink: suspend (String) -> String?) {
        val link = text.takeIf { "://" in it }?.let(PastedLinks::resolve)
        val target = if (link is LinkTarget.ShortLink) followShortLink(link.code)?.let(PastedLinks::resolve) else link
        when (target) {
            is LinkTarget.Video -> open(target.url)
            is LinkTarget.Channel -> navigator?.push(Route.Channel(target.url))
            is LinkTarget.Playlist -> navigator?.push(Route.Playlist(target.url))
            is LinkTarget.ShortLink, null -> search(text)
        }
    }

    // A video already playing moves to the new place instead of opening again on top of itself.
    fun open(url: String, positionMs: Long? = null, playing: RemotePlayback? = null) {
        if (positionMs != null && playing?.video?.url == url) {
            playing.seekTo(positionMs)
            playing.play()
        } else {
            navigator?.push(Route.Player(url, startMs = positionMs))
        }
    }

    // With nothing playing, a queued video starts right away instead of waiting in a queue nobody sees.
    fun enqueue(video: Video, next: Boolean) {
        val target = navigator ?: return
        if (target.current is Route.Player) queue.add(video, next) else target.push(Route.Player(video.id, preview = video))
    }

    internal fun bind(navigator: MockNavigator?, search: SearchSession?) {
        this.navigator = navigator
        this.search = search
    }
}

@Composable
internal fun BindRemoteRoutes(routes: RemoteRoutes, navigator: MockNavigator, search: SearchSession) {
    DisposableEffect(routes, navigator, search) {
        routes.bind(navigator, search)
        onDispose { routes.bind(null, null) }
    }
}

internal fun Route.remoteScreen(): RemoteScreen = when (this) {
    Route.Home -> RemoteScreen.Home
    Route.Search -> RemoteScreen.Search
    Route.Settings -> RemoteScreen.Settings
    is Route.Detail -> RemoteScreen.Detail
    is Route.Player -> RemoteScreen.Player
    Route.Subscriptions, Route.Live, Route.Library, is Route.Channel, is Route.Playlist, is Route.Podcast -> RemoteScreen.Browse
}
