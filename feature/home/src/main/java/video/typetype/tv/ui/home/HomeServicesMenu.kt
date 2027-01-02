package video.typetype.tv.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import video.typetype.tv.data.VideoService
import video.typetype.tv.resources.R

// The home's services, with the refresh button before them.
@Composable
fun HomeServicesMenu(
    available: List<VideoService>,
    chosen: Set<VideoService>,
    onToggle: (VideoService) -> Boolean,
    entry: FocusRequester,
    refreshEntry: FocusRequester,
    below: FocusRequester,
    before: FocusRequester,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ServicesMenu(
        available = available,
        chosen = chosen,
        onToggle = onToggle,
        entry = entry,
        below = below,
        menuDescription = R.string.home_services_menu,
        serviceDescription = R.string.home_service_toggle,
        modifier = modifier,
    ) {
        HomeRefreshButton(
            refreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.focusRequester(refreshEntry).focusProperties {
                down = below
                left = before
            },
        )
    }
}
