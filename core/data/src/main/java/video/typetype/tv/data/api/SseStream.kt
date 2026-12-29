package video.typetype.tv.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import video.typetype.tv.data.net.ApiClient
import java.io.IOException

// An answer that never ends, read until its collector leaves. Leaving cuts the call at once: a read that waits for the
// next event would keep the old connection open, and the server would go on sending to it.
internal fun ApiClient.events(
    path: String,
    query: Map<String, String?> = emptyMap(),
    refused: (Response) -> IOException,
): Flow<SseEvent> = callbackFlow {
    val call = http.newCall(Request.Builder().url(url(path, query)).header("Accept", "text/event-stream").build())
    launch(Dispatchers.IO) {
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw refused(response)
                val reader = SseReader(response.body.source())
                while (true) send(reader.next() ?: break)
            }
            close()
        } catch (failure: IOException) {
            // Cut by the collector that left, this is the end it asked for.
            ensureActive()
            close(failure)
        }
    }
    awaitClose { call.cancel() }
}
