package video.typetype.tv.ui.search

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.SearchResults
import video.typetype.tv.data.Video
import video.typetype.tv.resources.R
import video.typetype.tv.ui.components.ScreenFailure
import video.typetype.tv.ui.util.UiMessage

internal sealed interface ResultsState {
    data object Idle : ResultsState
    data object Loading : ResultsState
    data class Loaded(val pager: SearchPager) : ResultsState {
        val results: SearchResults get() = pager.first
    }
    data class Failed(val message: UiMessage) : ResultsState
}

internal class ResultsActions(
    val onOpen: (Video) -> Unit,
    val onOpenPlaylist: (String) -> Unit,
    val onOpenChannel: (String) -> Unit,
    val onRetry: () -> Unit,
    val onRestored: () -> Unit,
)

/** What the search shows at the right of the keyboard of TypeType. */
@Composable
internal fun ResultsPane(
    current: ResultsState,
    entry: FocusRequester,
    restoreId: String?,
    actions: ResultsActions,
    idle: @Composable () -> Unit,
) {
    when (current) {
        ResultsState.Idle -> idle()
        ResultsState.Loading -> ResultsSkeleton(Modifier.padding(top = 26.dp))
        is ResultsState.Failed -> ScreenFailure(current.message, onRetry = actions.onRetry)
        is ResultsState.Loaded -> if (current.results.size == 0) {
            MessagePanel(
                title = stringResource(R.string.search_empty_title),
                body = stringResource(R.string.search_empty_body),
            )
        } else if (current.results.playlists.isNotEmpty()) {
            PlaylistResults(
                current.pager.playlists,
                onOpen = { actions.onOpenPlaylist(it.url) },
                entry = entry,
                paging = CollectionPaging(current.pager.loadingMore, current.pager::loadMore),
            )
        } else if (current.results.channels.isNotEmpty()) {
            ChannelResults(
                current.pager.channels,
                onOpen = { actions.onOpenChannel(it.url) },
                entry = entry,
                paging = CollectionPaging(current.pager.loadingMore, current.pager::loadMore),
            )
        } else {
            ResultList(
                results = current.pager.videos,
                loadingMore = current.pager.loadingMore,
                onNearEnd = current.pager::loadMore,
                onOpen = actions.onOpen,
                entry = entry,
                restoreId = restoreId,
                onRestored = actions.onRestored,
            )
        }
    }
}
