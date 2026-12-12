package video.typetype.tv.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import video.typetype.tv.resources.R

fun likeIcon(liked: Boolean): ImageVector = if (liked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp

fun dislikeIcon(disliked: Boolean): ImageVector = if (disliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown

// What pressing the thumb does, so TalkBack tells the state and the action at once.
@Composable
fun likeAction(liked: Boolean): String = stringResource(if (liked) R.string.video_unlike else R.string.video_like)

@Composable
fun dislikeAction(disliked: Boolean): String = stringResource(if (disliked) R.string.video_undislike else R.string.video_dislike)
