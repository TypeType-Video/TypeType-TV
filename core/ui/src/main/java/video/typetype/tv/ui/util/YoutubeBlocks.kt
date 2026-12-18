package video.typetype.tv.ui.util

import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.data.net.refusedByYoutube
import video.typetype.tv.resources.R

// A video YouTube refuses to everyone: the server names why and sends its YouTube page, shown as a code to scan.
// One that needs a Google account shows the instance page that connects one instead, and can be tried again after.
fun describeYoutubeBlock(details: ApiFailure): UiMessage? {
    if (details.refusedByYoutube) {
        return UiMessage(
            if (details.recovering) R.string.player_youtube_repairing else R.string.player_youtube_blocked,
            transient = details.recovering,
        )
    }
    val youtube = details.youtubeUrl ?: return null
    details.youtubeConnectUrl?.let { connect ->
        val link = UiLink(connect, R.string.youtube_connect_scan, R.string.youtube_connect_qr_description, retry = true)
        return UiMessage(R.string.youtube_block_google_account, details.requestId, link = link)
    }
    val text = when (details.code) {
        "age_restricted" -> R.string.youtube_block_age
        "members_only" -> R.string.youtube_block_members
        "private_content" -> R.string.youtube_block_private
        "geographic_restriction" -> R.string.youtube_block_region
        "paid_content" -> R.string.youtube_block_paid
        "content_unavailable" -> R.string.load_error_unavailable
        else -> return null
    }
    val link = UiLink(youtube, R.string.youtube_block_scan, R.string.youtube_block_qr_description, retry = false)
    return UiMessage(text, details.requestId, link = link)
}
