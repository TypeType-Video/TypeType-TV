package video.typetype.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.LandingPage
import video.typetype.tv.data.LibrarySection
import video.typetype.tv.navigation.MockNavigator
import video.typetype.tv.navigation.Route

// The account's search source and landing page, applied once at start while the user is still on Home.
@Composable
internal fun ApplyStartupPreferences(repository: ContentRepository, sessions: TabSessions, navigator: MockNavigator) {
    LaunchedEffect(repository) {
        val startup = repository.startupPreferences()
        if (sessions.search.query.isEmpty()) sessions.search.source = startup.searchSource
        val section = when (startup.landing) {
            LandingPage.History -> LibrarySection.History
            LandingPage.Favorites -> LibrarySection.Favorites
            LandingPage.WatchLater -> LibrarySection.WatchLater
            LandingPage.Home -> null
        }
        if (section != null && navigator.current == Route.Home && navigator.stack.size == 1) {
            sessions.library.selected = section
            navigator.selectTab(Route.Library)
        }
    }
}
