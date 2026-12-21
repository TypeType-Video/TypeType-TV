package video.typetype.tv.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import video.typetype.tv.resources.R
import video.typetype.tv.data.ContentSource
import video.typetype.tv.data.HiddenPlace
import video.typetype.tv.data.HomeContent
import video.typetype.tv.data.PluginService
import video.typetype.tv.data.RecommendedPage
import video.typetype.tv.data.Shelf
import video.typetype.tv.data.Video
import video.typetype.tv.data.VideoService
import video.typetype.tv.data.owns
import video.typetype.tv.data.api.TypeTypeApi
import video.typetype.tv.data.dto.HomeRecommendationsDto
import video.typetype.tv.data.dto.LibraryVideoDto
import video.typetype.tv.data.dto.VideoItemDto
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.data.net.FailureCategory

class HomeLoader(
    private val api: TypeTypeApi,
    private val filter: ContentFilter,
    private val branding: DeArrowBranding,
    private val texts: TextProvider,
    // From the instance's /instance answer; without the recommender the home makes no recommender request at all.
    private val recommenderOffered: Boolean = false,
    private val recommendationsWaitMillis: Long = RECOMMENDATIONS_WAIT_MILLIS,
) {
    private val later = HomeLaterShelves(api, filter, branding, texts)

    // The first screen only: what the hero and the first rows need. The rows below are named in `later` and asked for
    // one by one as the home scrolls near them (laterShelf).
    suspend fun load(services: Set<VideoService> = ContentSource.extractors.toSet()): HomeContent = coroutineScope {
        val primary: VideoService = ContentSource.extractors.firstOrNull { it in services }
            ?: services.filterIsInstance<PluginService>().minByOrNull { it.serviceId }
            ?: ContentSource.YouTube
        val inServices = { video: Video -> services.any { it.owns(video.id) } }
        val sources = Sources(
            recommendations = fetch { api.homeRecommendations(RECOMMENDATION_LIMIT, source = primary) },
            history = fetch { api.history(HISTORY_SCAN) },
            subscriptions = fetch { api.subscriptionsFeed(FEED_LIMIT).videos },
            notifications = fetch { api.notifications().takeIf { it.available && it.unreadCount > 0 }?.items.orEmpty().map { it.video } },
        )
        // A busy server can take minutes to build the recommendations: the first screen shows the other rows without
        // them, and their rows load in place afterwards.
        val answered = withTimeoutOrNull(recommendationsWaitMillis) { sources.recommendations.await() }
        if (answered == null) sources.recommendations.cancel()
        val visibility = filter.visibility()
        val blocked = filter.blocked()
        val core = listOfNotNull(answered) + listOf(sources.history, sources.subscriptions).map { it.await() }
        val late = answered == null && !visibility.hideHomeRecommendations
        val answer = if (visibility.hideHomeRecommendations) null else answered?.getOrNull()
        val answeredRaw = blocked.filter(answer?.items.orEmpty().mapNotNull { it.toVideo() })
        val answeredVideos = if (primary is PluginService && primary.urlHosts.isEmpty()) answeredRaw else answeredRaw.filter(inServices)
        val hidden = if (visibility.hideContinueWatching) continuedIds(answer) else emptySet()
        val recommended = answeredVideos.filter { it.id !in hidden }.take(SHELF_LIMIT)
        // Without recommendations (a guest, or the account hides them) the hero comes from the trending videos. When
        // the account has rows of its own, slow trending videos do not hold the home back either.
        val ownRows = core.any { result -> result.getOrNull()?.let { it is List<*> && it.isNotEmpty() } == true }
        val trendingAnswer = when {
            recommended.isNotEmpty() -> null
            ownRows -> withTimeoutOrNull(recommendationsWaitMillis) { runCatching { api.trending(primary) } }
            else -> runCatching { api.trending(primary) }
        }
        if (core.all { it.isFailure } && trendingAnswer?.isSuccess != true) {
            throw core.first().exceptionOrNull() as? ApiException ?: unavailable()
        }
        val trending = blocked.filter(trendingAnswer?.getOrNull().orEmpty().mapNotNull { it.toVideo() }).take(SHELF_LIMIT)
        // While the recommender builds the page, the answer holds videos picked without the account's taste.
        val followed = if (late || recommenderOffered && answer?.preparing == true) {
            sources.subscriptions.videos(blocked).filter(inServices)
        } else {
            emptyList()
        }
        val featuredSource = followed.ifEmpty { recommended.ifEmpty { trending } }
        val featured = featuredSource.filter { it.description.isNotBlank() }.ifEmpty { featuredSource }.take(FEATURED_COUNT)
        val featuredIds = featured.map { it.id }.toSet()
        val continueWatching = if (visibility.hideContinueWatching) emptyList() else {
            sources.history.await().getOrNull().orEmpty()
                .filterNot { it.hiddenFromContinue }
                .mapNotNull { it.toVideo(resume = true, visibility.watchedThresholdPercent) }
                .filter { it.resumeFraction != null }
                .filter(inServices)
                .distinctBy { it.id }
        }
        val plainShelf = if (primary is PluginService) {
            Shelf(HomeLaterShelves.trendingId(primary), trendingTitle(primary), recommended.filter { it.id !in featuredIds })
        } else {
            shelf("recommended", R.string.shelf_recommended, recommended.filter { it.id !in featuredIds })
        }
        val rows = when {
            primary != ContentSource.YouTube -> null
            late -> RecommendedPage(emptyList(), null, pending = true)
            else -> answer?.let { recommendedPage(it, answeredVideos, featuredIds, plainShelf) }
        }
        val top = listOf(
            shelf("notifications", R.string.shelf_notifications, sources.notifications.videos(blocked).filter(inServices)),
            shelf(HiddenPlace.Continue.id, R.string.shelf_continue, blocked.filter(continueWatching)),
        ).filter { it.videos.isNotEmpty() }
        val trendingShelf = Shelf(HomeLaterShelves.trendingId(primary), trendingTitle(primary), trending)
        val rest = listOfNotNull(plainShelf.takeIf { rows == null }) + listOf(
            shelf(HiddenPlace.Subscriptions.id, R.string.shelf_subscriptions, sources.subscriptions.videos(blocked).filter(inServices)),
            trendingShelf,
        )
        val shelves = top + rest.filter { it.videos.isNotEmpty() }
        val heroes = featured.ifEmpty { (rows?.shelves.orEmpty() + shelves).firstOrNull()?.videos?.take(1).orEmpty() }
        val laterIds = later.ids(services, primary, visibility.hideShorts, shelves.map { it.id }.toSet())
        presented(HomeContent(featured = heroes, shelves = shelves, recommended = rows, recommendedSlot = top.size, later = laterIds))
    }

    suspend fun laterShelf(id: String, services: Set<VideoService>): Shelf? = later.load(id, services)

    private fun trendingTitle(source: VideoService): String = when (source) {
        ContentSource.BiliBili -> texts.text(R.string.shelf_trending_bilibili)
        ContentSource.NicoNico -> texts.text(R.string.shelf_trending_niconico)
        is PluginService -> texts.text(R.string.shelf_trending_service, source.name)
        else -> texts.text(R.string.shelf_trending)
    }

    /**
     * Asks for the recommender rows again (no cursor) or for the next slice of them. Only the recommendations are
     * requested, so a retry or a longer row never reloads the rest of the home.
     */
    suspend fun recommendedRows(cursor: String?, services: Set<VideoService> = ContentSource.extractors.toSet()): RecommendedPage {
        val blocked = filter.blocked()
        val answer = api.homeRecommendations(RECOMMENDATION_LIMIT, cursor)
        val videos = blocked.filter(answer.items.mapNotNull { it.toVideo() }).filter { video -> services.any { it.owns(video.id) } }
        if (cursor == null) {
            // Decided like the first answer of the home, which the home may not have waited for.
            val plain = shelf("recommended", R.string.shelf_recommended, videos)
            return recommendedPage(answer, videos, emptySet(), plain)
                ?: RecommendedPage(brandShelves(listOf(plain).filter { it.videos.isNotEmpty() }), null)
        }
        val shelves = brandShelves(recommendedShelves(answer.rows.orEmpty(), videos, emptySet(), Int.MAX_VALUE))
        return RecommendedPage(shelves, answer.nextCursor.takeIf { answer.hasMore })
    }

    // Null keeps the plain recommended shelf: the instance has no recommender, or the account has it off.
    private suspend fun recommendedPage(
        answer: HomeRecommendationsDto,
        videos: List<Video>,
        featuredIds: Set<String>,
        plainShelf: Shelf,
    ): RecommendedPage? {
        if (!recommenderOffered) return null
        val shelves = brandShelves(recommendedShelves(answer.rows.orEmpty(), videos, featuredIds, SHELF_LIMIT))
        val fallback = brandShelves(listOf(plainShelf).filter { it.videos.isNotEmpty() }).firstOrNull()
        if (shelves.isNotEmpty()) return RecommendedPage(shelves, answer.nextCursor.takeIf { answer.hasMore }, fallback = fallback)
        // No rows: the page is still building, or the build ran out of time (then the server does not say preparing).
        val pending = answer.preparing == true || recommenderOnForAccount()
        return if (pending) RecommendedPage(emptyList(), null, pending = true, fallback = fallback) else null
    }

    private suspend fun recommenderOnForAccount(): Boolean =
        try {
            api.recommenderSettings().enabled
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }

    private suspend fun brandShelves(shelves: List<Shelf>): List<Shelf> {
        if (shelves.isEmpty()) return shelves
        val branded = branding.apply(shelves.flatMap { it.videos }.distinctBy { it.id }).associateBy { it.id }
        return shelves.map { shelf -> shelf.copy(videos = shelf.videos.map { branded[it.id] ?: it }) }
    }

    private suspend fun presented(content: HomeContent): HomeContent {
        val everything = (content.featured + content.shelves.flatMap { it.videos }).distinctBy { it.id }
        val branded = branding.apply(everything).associateBy { it.id }
        return content.copy(
            featured = content.featured.map { branded[it.id] ?: it },
            shelves = content.shelves.map { shelf -> shelf.copy(videos = shelf.videos.map { branded[it.id] ?: it }) },
        )
    }

    private class Sources(
        val recommendations: Deferred<Result<HomeRecommendationsDto>>,
        val history: Deferred<Result<List<LibraryVideoDto>>>,
        val subscriptions: Deferred<Result<List<VideoItemDto>>>,
        val notifications: Deferred<Result<List<VideoItemDto>>>,
    )

    private fun <T> CoroutineScope.fetch(block: suspend () -> T): Deferred<Result<T>> = async { runCatching { block() } }

    private suspend fun Deferred<Result<List<VideoItemDto>>>.videos(blocked: BlockedSets): List<Video> =
        blocked.filter(await().getOrNull().orEmpty().mapNotNull { it.toVideo() }).take(SHELF_LIMIT)

    private fun shelf(id: String, titleRes: Int, videos: List<Video>) = Shelf(id, texts.text(titleRes), videos.take(SHELF_LIMIT))

    private fun unavailable() = ApiException(ApiFailure(FailureCategory.Network, null, null, "Unavailable", null))

    private companion object {
        const val RECOMMENDATION_LIMIT = 30
        const val HISTORY_SCAN = 80
        const val FEED_LIMIT = 24
        const val SHELF_LIMIT = 20
        const val FEATURED_COUNT = 4
        const val RECOMMENDATIONS_WAIT_MILLIS = 5_000L
    }
}
