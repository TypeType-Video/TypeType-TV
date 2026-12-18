package video.typetype.tv.ui.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.Glyph
import video.typetype.tv.ui.components.PillButton
import video.typetype.tv.ui.components.TextLabel

@Composable
private fun FeedNews.label(): String = pluralStringResource(
    if (more) R.plurals.subscriptions_new_videos_more else R.plurals.subscriptions_new_videos,
    count,
    count,
)

// Between the channels and the videos, where Up from the first row finds it.
@Composable
internal fun FeedNewsButton(news: FeedNews, requester: FocusRequester, modifier: Modifier = Modifier, onShow: () -> Unit) {
    val label = news.label()
    Box(modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
        PillButton(
            label = label,
            onClick = onShow,
            icon = Icons.Rounded.ArrowUpward,
            emphasized = true,
            description = stringResource(R.string.subscriptions_new_videos_description, label),
            modifier = Modifier.focusRequester(requester).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

// Further down the list the button is out of sight: this reminder says the way to it, and takes no focus.
@Composable
internal fun FeedNewsReminder(news: FeedNews, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(Palette.SurfaceRaised, CircleShape)
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(Icons.Rounded.ArrowUpward, Palette.AccentSoft, 18)
        TextLabel(news.label(), Type.Body, color = { Palette.TextHigh })
        TextLabel(stringResource(R.string.subscriptions_new_videos_back), Type.Meta, color = { Palette.TextMid })
    }
}
