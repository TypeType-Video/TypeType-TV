package video.typetype.tv.data

import androidx.annotation.StringRes

data class Channel(
    val id: String,
    val name: String,
    val handle: String,
    val subscribers: String,
    val url: String = "",
    val avatarUrl: String? = null,
)

data class Chapter(
    val title: String,
    val startSeconds: Int,
    val thumbnailUrl: String? = null,
)

data class Video(
    val id: String,
    val title: String,
    val channel: Channel,
    val durationSeconds: Int,
    val views: ViewCount = ViewCount.Unknown,
    val publishedAtMillis: Long = 0L,
    val genre: String,
    val description: String,
    val resumeFraction: Float? = null,
    val isLive: Boolean = false,
    // An ended live, in processing or not: Server marks it live content once it has a length.
    val isLiveRecording: Boolean = false,
    val quality: String = "",
    val chapters: List<Chapter> = emptyList(),
    val focusY: Float = 0.5f,
    val thumbnailUrl: String? = null,
    // A Twitch live's recording in progress: the web rewinds into it, the TV offers to start the live over.
    val liveRecording: LiveRecording? = null,
) {
    val source: ContentSource? get() = ContentSource.of(id)
    val isShort: Boolean get() = "/shorts/" in id
}

data class LiveRecording(val id: String, val startedAtMillis: Long)

data class Shelf(
    val id: String,
    val title: String,
    val videos: List<Video>,
    val wide: Boolean = false,
)

data class HomeContent(
    val featured: List<Video>,
    val shelves: List<Shelf>,
    // Only on instances that run the recommender: its rows take the place at recommendedSlot among the shelves.
    val recommended: RecommendedPage? = null,
    val recommendedSlot: Int = 0,
    // The rows below the first screen, in order: each is asked for with homeShelf when the home scrolls near it.
    val later: List<String> = emptyList(),
)

// The Live tab's first rows, and the rows below them to ask for with liveShelf as the tab scrolls near them.
data class LiveContent(
    val shelves: List<Shelf>,
    val later: List<String> = emptyList(),
    val linkRefused: Boolean = false,
)

sealed interface LibrarySection {
    val id: String

    data object History : LibrarySection {
        override val id = "history"
    }

    data object Liked : LibrarySection {
        override val id = "favorites"
    }

    data object WatchLater : LibrarySection {
        override val id = "watch-later"
    }

    data object Downloads : LibrarySection {
        override val id = "downloads"
    }

    data class Saved(
        override val id: String,
        val url: String,
        val name: String,
        val count: Int,
    ) : LibrarySection

    data class Playlist(
        override val id: String,
        val name: String,
        val count: Int,
    ) : LibrarySection
}

sealed interface SettingItem {
    val id: String

    data class Blocked(
        override val id: String,
        val name: String,
    ) : SettingItem

    data class Toggle(
        override val id: String,
        @StringRes val titleRes: Int,
        @StringRes val summaryRes: Int,
        val defaultValue: Boolean,
        // Shown before turning it on, when Android has to give its permission first.
        @StringRes val permissionRes: Int? = null,
    ) : SettingItem

    data class Choice(
        override val id: String,
        @StringRes val titleRes: Int,
        val options: List<String>,
        val defaultIndex: Int,
        val wireValues: List<String> = options,
        @StringRes val summaryRes: Int? = null,
    ) : SettingItem

    data class Info(
        override val id: String,
        @StringRes val titleRes: Int,
        val value: String,
    ) : SettingItem

    data class Action(
        override val id: String,
        @StringRes val titleRes: Int,
        @StringRes val summaryRes: Int,
        val titleArg: String = "",
    ) : SettingItem

    data class Guide(
        override val id: String,
        @StringRes val titleRes: Int,
        @StringRes val summaryRes: Int,
        val text: String,
    ) : SettingItem

    data class Text(
        override val id: String,
        @StringRes val titleRes: Int,
        val value: String,
        val maxLength: Int,
    ) : SettingItem
}

data class BlockedChannel(
    val url: String,
    val name: String,
)

data class SettingsGroup(
    val id: String,
    @StringRes val titleRes: Int,
    val items: List<SettingItem>,
)

data class VideoActivity(
    val watchLater: Boolean = false,
    val liked: Boolean = false,
    val disliked: Boolean = false,
    val subscribed: Boolean = false,
    val resumePositionMs: Long = 0L,
    val watchedThresholdPercent: Int = 0,
)

// Where a video can be taken out without leaving the history or the recommendations; the id is also its home row's.
enum class HiddenPlace(val id: String) {
    Continue("continue"),
    Subscriptions("subscriptions"),
}

fun Video.withResume(positionMs: Long, watchedThresholdPercent: Int = 0): Video {
    if (durationSeconds <= 0 || positionMs < RESUME_MINIMUM_MS) return this
    if (WatchedRule.isWatched(positionMs, durationSeconds.toLong(), watchedThresholdPercent)) return this
    return copy(resumeFraction = (positionMs / MILLIS_PER_SECOND.toFloat() / durationSeconds).coerceIn(0f, 1f))
}

private const val RESUME_MINIMUM_MS = 5_000L
private const val MILLIS_PER_SECOND = 1_000

data class PlaylistChoice(
    val id: String,
    val name: String,
    val count: Int,
    val contains: Boolean,
)
