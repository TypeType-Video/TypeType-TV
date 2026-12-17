package video.typetype.tv.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import video.typetype.tv.data.SearchKind
import video.typetype.tv.data.Video
import video.typetype.tv.data.VideoService
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Dimens
import video.typetype.tv.ui.components.SearchBar
import video.typetype.tv.ui.components.VoiceKey
import video.typetype.tv.ui.components.displayName
import video.typetype.tv.ui.util.trapFocusDown

internal class SystemSearchContent(
    val sources: List<VideoService>,
    val ideas: List<String>,
    val suggestions: List<String>,
    val trending: List<Video>,
)

internal class SystemSearchFocus(
    val field: FocusRequester,
    val kindTab: FocusRequester,
    val resultsEntry: FocusRequester,
)

/**
 * The search laid out for the keyboard of the system: the bar takes the whole width with the services at its right,
 * and below it one grid with the kinds of result, the words to pick and the results across the whole screen.
 */
@Composable
internal fun SystemSearchLayout(
    session: SearchSession,
    state: ResultsState,
    content: SystemSearchContent,
    focus: SystemSearchFocus,
    voice: VoiceKey?,
    restoreId: String?,
    actions: ResultsActions,
    onSearch: () -> Unit,
    onPick: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = Dimens.SafeStart, end = Dimens.SafeEnd, top = Dimens.TabContentTop),
    ) {
        SearchBar(
            query = session.query,
            onQueryChange = { session.query = it },
            onSearch = onSearch,
            placeholder = stringResource(R.string.search_bar_hint, session.source.displayName()),
            field = focus.field,
            voice = voice,
        ) {
            if (content.sources.size > 1) {
                ServicePicker(content.sources, session.source) {
                    session.source = it
                    session.kind = SearchKind.available(it).first()
                }
            }
        }
        SystemResults(
            state = state,
            session = session,
            content = content,
            focus = focus,
            restoreId = restoreId,
            actions = actions,
            onPick = onPick,
            modifier = Modifier.weight(1f).fillMaxWidth().trapFocusDown(),
        )
    }
}
