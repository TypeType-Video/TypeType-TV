package video.typetype.tv.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.HiddenPlace
import video.typetype.tv.data.HomeContent
import video.typetype.tv.data.MockCatalog
import video.typetype.tv.data.RecommendedPage
import video.typetype.tv.data.Shelf

class HomeSessionTest {
    private val videos = MockCatalog.all.take(3)
    private val session = HomeSession()

    private fun show(continueCount: Int) {
        val shelves = listOf(
            Shelf("continue", "Continue watching", videos.take(continueCount)),
            Shelf("subscriptions", "Subscriptions", videos),
        )
        val page = RecommendedPage(listOf(Shelf("topic", "Topic", videos)), null)
        val content = HomeContent(featured = videos, shelves = shelves, recommended = page, recommendedSlot = 1)
        session.show(content, setOf(ContentSource.YouTube), refresh = 0)
    }

    private fun shelf(id: String) = session.content?.shelves?.firstOrNull { it.id == id }?.videos

    @Test
    fun aHiddenVideoLeavesOnlyItsRow() {
        show(continueCount = 2)
        session.remove(HiddenPlace.Continue, videos[0])

        assertEquals(listOf(videos[1]), shelf("continue"))
        assertEquals(videos, shelf("subscriptions"))
        assertEquals(1, session.content?.recommendedSlot)
    }

    @Test
    fun theRowGoesWithItsLastVideoAndKeepsTheRecommendedRows() {
        show(continueCount = 1)
        val recommended = session.recommendedFor(checkNotNull(session.content))
        session.remove(HiddenPlace.Continue, videos[0])

        assertEquals(listOf("subscriptions"), session.content?.shelves?.map { it.id })
        assertEquals(0, session.content?.recommendedSlot)
        assertSame(recommended, session.recommendedFor(checkNotNull(session.content)))
    }

    @Test
    fun theFeaturedVideosGoAroundTheEnds() {
        show(continueCount = 1)
        session.stepHero(-1)
        assertEquals(videos.lastIndex, session.heroIndex)
        session.stepHero(1)
        assertEquals(0, session.heroIndex)
    }

    @Test
    fun aHiddenVideoKeepsTheFeaturedOneAndANewHomeStartsAtTheFirst() {
        show(continueCount = 1)
        session.stepHero(1)
        session.remove(HiddenPlace.Continue, videos[0])
        assertEquals(1, session.heroIndex)
        show(continueCount = 1)
        assertEquals(0, session.heroIndex)
    }
}
