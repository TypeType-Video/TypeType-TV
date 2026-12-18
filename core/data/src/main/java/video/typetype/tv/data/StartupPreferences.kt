package video.typetype.tv.data

enum class LandingPage { Home, History, Liked, WatchLater }

data class StartupPreferences(
    val landing: LandingPage = LandingPage.Home,
    val searchSource: VideoService = ContentSource.YouTube,
)
