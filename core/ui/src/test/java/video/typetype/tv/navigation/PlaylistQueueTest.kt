package video.typetype.tv.navigation

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.data.Channel
import video.typetype.tv.data.Video

class PlaylistQueueTest {
    @Test
    fun `the playlist plays in its order from the chosen video`() {
        val queue = PlaylistQueue(videos(1..4))
        assertEquals(listOf("v3", "v4"), queue.upcoming("v2").map { it.id })
        assertEquals("v1", queue.previous("v2")?.id)
        assertNull(queue.previous("v1"))
        assertTrue(queue.upcoming("v4").isEmpty())
    }

    @Test
    fun `a video outside the playlist has nothing queued`() {
        val queue = PlaylistQueue(videos(1..3))
        assertTrue(queue.upcoming("other").isEmpty())
        assertTrue("v2" in queue)
    }

    @Test
    fun `the next page loads only near the end of what is loaded`() = runBlocking {
        val asked = mutableListOf<String>()
        val queue = PlaylistQueue(videos(1..20), cursor = "page2", loadPage = { cursor ->
            asked += cursor
            QueuePage(videos(21..40), next = null)
        })
        queue.loadAhead("v5")
        assertTrue(asked.isEmpty())
        queue.loadAhead("v12")
        assertEquals(listOf("page2"), asked)
        assertEquals(40, queue.videos.size)
        queue.loadAhead("v39")
        assertEquals(1, asked.size)
    }

    @Test
    fun `a failed page is asked again later`() = runBlocking {
        var fail = true
        val queue = PlaylistQueue(videos(1..2), cursor = "page2", loadPage = {
            if (fail) throw IOException("offline")
            QueuePage(videos(3..4), next = null)
        })
        queue.loadAhead("v1")
        assertEquals(2, queue.videos.size)
        fail = false
        queue.loadAhead("v2")
        assertEquals(listOf("v3", "v4"), queue.upcoming("v2").map { it.id })
    }

    @Test
    fun `a shuffled playlist keeps every video once`() {
        val queue = PlaylistQueue(videos(1..30), shuffleSeed = 7L)
        assertEquals(videos(1..30).map { it.id }.toSet(), queue.videos.map { it.id }.toSet())
        assertEquals(30, queue.videos.size)
        assertTrue(queue.videos.map { it.id } != videos(1..30).map { it.id })
    }

    private fun videos(range: IntRange) = range.map { index ->
        Video(
            id = "v$index",
            title = "Video $index",
            channel = Channel(id = "c", name = "Channel", handle = "", subscribers = ""),
            durationSeconds = 60,
            genre = "",
            description = "",
        )
    }
}
