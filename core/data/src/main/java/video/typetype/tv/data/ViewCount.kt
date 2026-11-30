package video.typetype.tv.data

// A view count kept as a number, so each screen words it in the viewer's language. On a live stream the server's
// count is the audience connected right now.
data class ViewCount(val count: Long, val watchingNow: Boolean = false) {
    val known: Boolean get() = count >= 0L

    companion object {
        val Unknown = ViewCount(-1L)
    }
}
