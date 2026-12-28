package video.typetype.tv.ui

import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.HomeContent
import video.typetype.tv.data.MockContentRepository
import video.typetype.tv.data.VideoService
import video.typetype.tv.data.device.HomeServices
import video.typetype.tv.data.device.MemoryDeviceStore
import video.typetype.tv.resources.R
import video.typetype.tv.ui.home.HomeScreen
import video.typetype.tv.ui.home.HomeSession

// YouTube can be out of reach while another service answers: the home then has rows and nothing featured.
class HomeWithoutFeaturedTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val mock = MockContentRepository(0)
    private val answer = CompletableDeferred<Unit>()
    private val repository = object : ContentRepository by mock {
        override suspend fun home(services: Set<VideoService>, refresh: Boolean): HomeContent {
            answer.await()
            return mock.home(services, refresh).copy(featured = emptyList())
        }
    }

    @Test
    fun theFirstCardGetsTheFocusOnceTheRowsAreThere() {
        rule.setContent {
            HomeScreen(repository, remember { HomeSession() }, HomeServices(MemoryDeviceStore()), onOpen = {}, onPlay = {})
        }
        val loading = hasContentDescription(rule.activity.getString(R.string.loading))
        rule.waitUntil(TIMEOUT) { rule.onAllNodes(loading).fetchSemanticsNodes().isNotEmpty() }
        answer.complete(Unit)
        rule.waitUntil(TIMEOUT) { rule.onAllNodes(isFocused() and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT = 8_000L
    }
}
