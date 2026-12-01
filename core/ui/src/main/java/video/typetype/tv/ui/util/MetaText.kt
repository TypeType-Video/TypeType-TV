package video.typetype.tv.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import video.typetype.tv.data.Comment
import video.typetype.tv.data.PublicPlaylist
import video.typetype.tv.data.Video
import video.typetype.tv.data.ViewCount
import video.typetype.tv.data.remote.Formatters
import video.typetype.tv.resources.R

@Composable
fun viewsText(views: ViewCount): String? {
    if (!views.known) return null
    val words = if (views.watchingNow) R.plurals.meta_watching else R.plurals.meta_views
    return pluralStringResource(words, views.count.toQuantity(), Formatters.compactCount(views.count))
}

@Composable
fun ageText(atMillis: Long, nowMillis: Long = System.currentTimeMillis()): String? {
    val age = Age.of(nowMillis, atMillis) ?: return null
    val words = when (age.unit) {
        Age.Unit.Now -> return stringResource(R.string.meta_age_now)
        Age.Unit.Minute -> R.plurals.meta_age_minutes
        Age.Unit.Hour -> R.plurals.meta_age_hours
        Age.Unit.Day -> R.plurals.meta_age_days
        Age.Unit.Week -> R.plurals.meta_age_weeks
        Age.Unit.Month -> R.plurals.meta_age_months
        Age.Unit.Year -> R.plurals.meta_age_years
    }
    val amount = age.amount.toQuantity()
    return pluralStringResource(words, amount, amount)
}

@Composable
fun statsLine(video: Video, vararg more: String?): String =
    metaLine(viewsText(video.views), ageText(video.publishedAtMillis), *more)

// A Twitch category shows its live audience where a playlist shows its author.
@Composable
fun playlistByline(playlist: PublicPlaylist): String = playlist.audience?.let { viewsText(it) } ?: playlist.uploader

@Composable
fun commentAge(comment: Comment): String = ageText(comment.publishedAtMillis) ?: comment.publishedText

private fun Long.toQuantity(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

data class Age(val unit: Unit, val amount: Long) {
    enum class Unit { Now, Minute, Hour, Day, Week, Month, Year }

    companion object {
        fun of(nowMillis: Long, thenMillis: Long): Age? {
            if (thenMillis <= 0L || thenMillis > nowMillis) return null
            val minutes = (nowMillis - thenMillis) / MINUTE_MS
            return when {
                minutes < 1L -> Age(Unit.Now, 0L)
                minutes < HOUR -> Age(Unit.Minute, minutes)
                minutes < DAY -> Age(Unit.Hour, minutes / HOUR)
                minutes < WEEK -> Age(Unit.Day, minutes / DAY)
                minutes < MONTH -> Age(Unit.Week, minutes / WEEK)
                minutes < YEAR -> Age(Unit.Month, minutes / MONTH)
                else -> Age(Unit.Year, minutes / YEAR)
            }
        }

        private const val MINUTE_MS = 60_000L
        private const val HOUR = 60L
        private const val DAY = HOUR * 24L
        private const val WEEK = DAY * 7L
        private const val MONTH = DAY * 30L
        private const val YEAR = DAY * 365L
    }
}
