package video.typetype.tv.ui.remote

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import video.typetype.tv.data.RemoteScreen
import video.typetype.tv.navigation.MockNavigator
import video.typetype.tv.navigation.Route
import video.typetype.tv.ui.search.SearchSession

// The phone remote's view of the screens: which one shows (the phone adapts its buttons to it) and the moves it can
// ask for besides keys. Bound by the app root, which owns the navigation.
class RemoteRoutes {
    private var navigator by mutableStateOf<MockNavigator?>(null)
    private var search: SearchSession? = null

    val screen: RemoteScreen get() = navigator?.current?.remoteScreen() ?: RemoteScreen.Home

    fun home() {
        navigator?.selectTab(Route.Home)
    }

    fun search(text: String) {
        val target = navigator ?: return
        target.selectTab(Route.Search)
        search?.query = text
    }

    fun open(url: String) {
        navigator?.push(Route.Player(url))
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
