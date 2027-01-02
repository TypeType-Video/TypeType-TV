package video.typetype.tv.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import video.typetype.tv.data.HiddenPlace
import video.typetype.tv.data.HomeContent
import video.typetype.tv.data.Video
import video.typetype.tv.data.VideoService

data class HomeAnchor(val shelfIndex: Int, val itemIndex: Int)

class HomeSession {
    val heroEntry = FocusRequester()
    val servicesEntry = FocusRequester()
    var content by mutableStateOf<HomeContent?>(null)
        private set
    var anchor by mutableStateOf<HomeAnchor?>(null)

    // Kept with the session so coming back from a featured video shows that video again.
    var heroIndex by mutableIntStateOf(0)
        private set

    // The services `content` was loaded for; another choice reloads the home while the current one stays on screen.
    var services by mutableStateOf<Set<VideoService>?>(null)
        private set
    var reloading by mutableStateOf(false)
    val later = LaterRows()

    var refreshes by mutableIntStateOf(0)
        private set
    private var shownRefresh = 0

    fun refresh() {
        refreshes++
    }

    // Moves to another featured video, around the ends.
    fun stepHero(step: Int) {
        val count = content?.featured?.size ?: return
        if (count > 0) heroIndex = (heroIndex + step).mod(count)
    }

    fun isCurrent(chosen: Set<VideoService>): Boolean = content != null && services == chosen && shownRefresh == refreshes

    // Kept with the session so paged and retried rows survive opening a video and coming back.
    private var recommended: Pair<HomeContent, RecommendedShelves>? = null

    fun show(loaded: HomeContent, chosen: Set<VideoService>, refresh: Int) {
        if ((services != null && services != chosen) || refresh != shownRefresh) anchor = null
        content = loaded
        heroIndex = 0
        services = chosen
        shownRefresh = refresh
        later.clear()
    }

    // Drops a video the viewer took out of a row. The row goes with its last video.
    fun remove(place: HiddenPlace, video: Video) {
        val shown = content ?: return
        val shelves = shown.shelves.map { shelf ->
            if (shelf.id == place.id) shelf.copy(videos = shelf.videos.filterNot { it.id == video.id }) else shelf
        }
        val kept = shelves.filter { it.videos.isNotEmpty() }
        val above = shelves.take(shown.recommendedSlot).count { it.videos.isEmpty() }
        val changed = shown.copy(shelves = kept, recommendedSlot = shown.recommendedSlot - above)
        // The recommender rows paged in so far belong to the same home.
        recommended = recommended?.takeIf { it.first === shown }?.let { changed to it.second } ?: recommended
        content = changed
    }

    fun recommendedFor(content: HomeContent): RecommendedShelves? {
        val page = content.recommended ?: return null
        recommended?.takeIf { it.first === content }?.let { return it.second }
        return RecommendedShelves(page).also { recommended = content to it }
    }
}
