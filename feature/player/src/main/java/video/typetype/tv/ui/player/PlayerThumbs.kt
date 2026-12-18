package video.typetype.tv.ui.player

import androidx.compose.runtime.Composable
import video.typetype.tv.data.TwitchUrls
import video.typetype.tv.data.Video
import video.typetype.tv.ui.components.CircleButton
import video.typetype.tv.ui.components.dislikeAction
import video.typetype.tv.ui.components.dislikeIcon
import video.typetype.tv.ui.components.likeAction
import video.typetype.tv.ui.components.likeIcon
import video.typetype.tv.ui.detail.VideoActivityController

class PlayerThumbs(
    val liked: Boolean,
    val disliked: Boolean,
    val onLike: () -> Unit,
    val onDislike: () -> Unit,
)

// Null for Twitch: its videos live outside the server library.
internal fun VideoActivityController.thumbs(video: Video): PlayerThumbs? {
    if (TwitchUrls.parse(video.id) != null) return null
    return PlayerThumbs(
        liked = activity.liked,
        disliked = activity.disliked,
        onLike = { if (loaded) setLiked(video, !activity.liked) },
        onDislike = { if (loaded) setDisliked(video, !activity.disliked) },
    )
}

@Composable
internal fun ThumbButtons(thumbs: PlayerThumbs) {
    CircleButton(
        likeIcon(thumbs.liked), likeAction(thumbs.liked), thumbs.onLike, emphasized = thumbs.liked, labelOnFocus = true,
    )
    CircleButton(
        dislikeIcon(thumbs.disliked), dislikeAction(thumbs.disliked), thumbs.onDislike, emphasized = thumbs.disliked, labelOnFocus = true,
    )
}
