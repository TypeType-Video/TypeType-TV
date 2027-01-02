package video.typetype.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.LandingPage
import video.typetype.tv.data.LibrarySection
import video.typetype.tv.data.device.LiveServices
import video.typetype.tv.navigation.MockNavigator
import video.typetype.tv.navigation.Route
import video.typetype.tv.ui.util.tryLoad

// The account's search source and landing page, applied once at start while the user is still on Home.
@Composable
internal fun ApplyStartupPreferences(repository: ContentRepository, sessions: TabSessions, navigator: MockNavigator) {
    LaunchedEffect(repository) {
        val startup = repository.startupPreferences()
        if (sessions.search.query.isEmpty()) sessions.search.source = startup.searchSource
        val section = when (startup.landing) {
            LandingPage.History -> LibrarySection.History
            LandingPage.Liked -> LibrarySection.Liked
            LandingPage.WatchLater -> LibrarySection.WatchLater
            LandingPage.Home -> null
        }
        if (section != null && navigator.current == Route.Home && navigator.stack.size == 1) {
            sessions.library.selected = section
            navigator.selectTab(Route.Library)
        }
    }
}

// Twitch at once, the plugins when the server has listed them.
@Composable
internal fun OfferLiveServices(repository: ContentRepository, services: LiveServices) {
    LaunchedEffect(repository) {
        val twitch = listOfNotNull(ContentSource.Twitch.takeIf { repository.twitchAccount != null })
        services.offer(twitch)
        tryLoad({}) { repository.homePluginServices() }?.let { services.offer(twitch + it) }
    }
}
