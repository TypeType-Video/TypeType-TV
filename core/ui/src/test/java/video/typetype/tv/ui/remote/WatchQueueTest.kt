package video.typetype.tv.ui.remote

import org.junit.Assert.assertEquals
import org.junit.Test
import video.typetype.tv.data.Channel
import video.typetype.tv.data.Video

class WatchQueueTest {
    private val queue = WatchQueue()

    @Test
    fun playNextGoesFirstAndAddGoesLast() {
        queue.add(video("a"), next = false)
        queue.add(video("b"), next = false)
        queue.add(video("c"), next = true)
        assertEquals(listOf("c", "a", "b"), queue.videos.map { it.id })
    }

    @Test
    fun aVideoQueuedTwiceMovesInsteadOfPlayingTwice() {
        queue.add(video("a"), next = false)
        queue.add(video("b"), next = false)
        queue.add(video("a"), next = false)
        assertEquals(listOf("b", "a"), queue.videos.map { it.id })
        queue.add(video("a"), next = true)
        assertEquals(listOf("a", "b"), queue.videos.map { it.id })
    }

    @Test
    fun aVideoLeavesTheQueueOnceItStarts() {
        queue.add(video("a"), next = false)
        queue.add(video("b"), next = false)
        queue.started("a")
        queue.started("elsewhere")
        assertEquals(listOf("b"), queue.videos.map { it.id })
    }

    private fun video(id: String) = Video(id, id, Channel("", "Channel", "", ""), 60, genre = "", description = "")
}
