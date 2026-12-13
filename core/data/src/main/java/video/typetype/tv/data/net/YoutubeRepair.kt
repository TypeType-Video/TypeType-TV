package video.typetype.tv.data.net

import kotlinx.coroutines.delay

const val YOUTUBE_REFUSED = "provider_access_blocked"

val ApiFailure.refusedByYoutube: Boolean get() = code == YOUTUBE_REFUSED

val ApiFailure.repairDelayMillis: Long get() = (retryAfterMillis ?: REPAIR_DELAY_MILLIS).coerceIn(MIN_REPAIR_DELAY_MILLIS, MAX_REPAIR_DELAY_MILLIS)

// Asks again for as long as the server says it is switching to a connection YouTube accepts.
suspend fun <T> throughYoutubeRepair(onWait: () -> Unit = {}, block: suspend () -> T): T {
    while (true) {
        try {
            return block()
        } catch (failure: ApiException) {
            if (!failure.failure.recovering) throw failure
            onWait()
            delay(failure.failure.repairDelayMillis)
        }
    }
}

private const val REPAIR_DELAY_MILLIS = 2_000L
private const val MIN_REPAIR_DELAY_MILLIS = 500L
private const val MAX_REPAIR_DELAY_MILLIS = 5_000L
