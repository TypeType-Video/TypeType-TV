package video.typetype.tv.ui.util

import androidx.annotation.StringRes

data class UiMessage(
    @StringRes val textRes: Int,
    val requestId: String? = null,
    val transient: Boolean = false,
    val args: List<String> = emptyList(),
    val link: UiLink? = null,
)

// A page the viewer opens on their phone by scanning its code; [retry] keeps Try again for after they have.
data class UiLink(
    val url: String,
    @StringRes val caption: Int,
    @StringRes val description: Int,
    val retry: Boolean,
)
