package video.typetype.tv.ui.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import video.typetype.tv.data.ChannelSummary
import video.typetype.tv.data.FeedWait
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Dimens
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.components.WaitingChannel
import video.typetype.tv.ui.components.WaitingTv

private val PaneHeight = 220.dp
private val TvSize = 150.dp

// The server goes on when the viewer leaves: coming back shows how far it is by then.
@Composable
internal fun FeedWaiting(wait: FeedWait, channels: List<ChannelSummary>, modifier: Modifier = Modifier) {
    val shown = remember(channels) {
        val pictured = channels.filter { it.avatarUrl != null }.ifEmpty { channels }
        pictured.map { WaitingChannel(it.name, it.avatarUrl) }
    }
    Box(modifier.height(PaneHeight), contentAlignment = Alignment.TopCenter) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)) {
            repeat(FEED_COLUMNS) {
                Box(Modifier.weight(1f).height(146.dp).background(Palette.Surface.copy(alpha = 0.4f), Shapes.Card))
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            WaitingTv(shown, wait.held, Palette.Ink, Modifier.size(TvSize))
            TextLabel(
                if (wait.held) stringResource(R.string.subscriptions_wait_refused_title)
                else pluralStringResource(R.plurals.subscriptions_wait_title, wait.channels, wait.channels),
                Type.Headline.copy(textAlign = TextAlign.Center),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Spacer(Modifier.height(4.dp))
            TextLabel(
                when {
                    wait.held -> stringResource(R.string.subscriptions_wait_refused)
                    wait.secondsLeft > 5 -> stringResource(R.string.subscriptions_wait_seconds, wait.secondsLeft)
                    else -> stringResource(R.string.subscriptions_wait_almost)
                },
                Type.Body.copy(textAlign = TextAlign.Center),
            )
        }
    }
}
