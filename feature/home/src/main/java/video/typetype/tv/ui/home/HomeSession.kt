package video.typetype.tv.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.HomeContent

data class HomeAnchor(val shelfIndex: Int, val itemIndex: Int)

class HomeSession {
    val heroEntry = FocusRequester()
    val servicesEntry = FocusRequester()
    var content by mutableStateOf<HomeContent?>(null)
        private set
    var anchor by mutableStateOf<HomeAnchor?>(null)

    // The services `content` was loaded for; another choice reloads the home while the current one stays on screen.
    var services by mutableStateOf<Set<ContentSource>?>(null)
        private set
    var reloading by mutableStateOf(false)
    val later = LaterRows()

    // Presses on Refresh; the home on screen was loaded for `shownRefresh` of them.
    var refreshes by mutableIntStateOf(0)
        private set
    private var shownRefresh = 0

    fun refresh() {
        refreshes++
    }

    fun isCurrent(chosen: Set<ContentSource>): Boolean = content != null && services == chosen && shownRefresh == refreshes

    // Kept with the session so paged and retried rows survive opening a video and coming back.
    private var recommended: Pair<HomeContent, RecommendedShelves>? = null

    fun show(loaded: HomeContent, chosen: Set<ContentSource>, refresh: Int) {
        if ((services != null && services != chosen) || refresh != shownRefresh) anchor = null
        content = loaded
        services = chosen
        shownRefresh = refresh
        later.clear()
    }

    fun recommendedFor(content: HomeContent): RecommendedShelves? {
        val page = content.recommended ?: return null
        recommended?.takeIf { it.first === content }?.let { return it.second }
        return RecommendedShelves(page).also { recommended = content to it }
    }
}
