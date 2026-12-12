package video.typetype.tv.playback

import dev.typetype.player.PlaybackLiveWindow
import dev.typetype.player.PlaybackSegment
import dev.typetype.player.PlaybackTrack
import dev.typetype.player.PlaybackTrackKind
import dev.typetype.player.PlaybackWindow
import okhttp3.HttpUrl
import video.typetype.tv.data.dto.SabrLiveDto
import video.typetype.tv.data.dto.SabrTrackDto
import video.typetype.tv.data.dto.SabrWindowDto
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.data.net.FailureCategory

class SabrWindowMapper(private val apiBase: HttpUrl) {
    fun map(dto: SabrWindowDto, session: SabrSession, previous: PlaybackWindow? = null): PlaybackWindow {
        if (!dto.ready) contract("window is not ready")
        if (dto.generation != session.generation) contract("window generation does not match the session")
        if (dto.sessionId.isNotBlank() && dto.sessionId != session.sessionId) contract("window belongs to another session")
        val audio = dto.audio ?: contract("window has no audio track")
        val live = dto.live?.let(::liveWindow)
        val ending = Ending(dto.endOfStream || live?.active == true, dto.durationMs * MICROS_PER_MILLI)
        val audioTrack = track(audio, session, session.tuple.audioItag, PlaybackTrackKind.Audio, previous?.audio, ending)
        val videoTrack = dto.video?.let {
            track(it, session, session.tuple.videoItag, PlaybackTrackKind.Video, previous?.video, ending)
        }
        val durationUs = maxOf(dto.durationMs * MICROS_PER_MILLI, live?.headPositionUs ?: 0L)
        return try {
            PlaybackWindow(
                generation = dto.generation,
                durationUs = durationUs,
                startPositionUs = dto.startTimeMs * MICROS_PER_MILLI,
                endOfStream = dto.endOfStream,
                audio = audioTrack,
                video = videoTrack,
                live = live,
            )
        } catch (failure: IllegalArgumentException) {
            contract("window is inconsistent")
        }
    }

    private fun liveWindow(dto: SabrLiveDto): PlaybackLiveWindow = try {
        PlaybackLiveWindow(
            active = dto.active,
            postLiveDvr = dto.postLiveDvr,
            headPositionUs = dto.headTimeMs * MICROS_PER_MILLI,
            seekableStartPositionUs = dto.seekableStartMs * MICROS_PER_MILLI,
            seekableEndPositionUs = dto.seekableEndMs * MICROS_PER_MILLI,
            atLiveEdge = dto.atLiveEdge,
            targetLatencyUs = dto.targetLatencyMs * MICROS_PER_MILLI,
        )
    } catch (failure: IllegalArgumentException) {
        contract("live window is inconsistent")
    }

    private class Ending(val keepsTracks: Boolean, val durationUs: Long)

    // The last windows of a video bring no new segment for a track that was already sent to its end, sometimes a
    // window before the server marks the end of the stream: the track keeps the segments of the window before, as
    // TypeType-Android does on the end of the stream, instead of failing a few seconds before the end. A live whose
    // next segment is still being made keeps them too.
    private fun track(
        dto: SabrTrackDto,
        session: SabrSession,
        itag: Int,
        kind: PlaybackTrackKind,
        previous: PlaybackTrack?,
        ending: Ending,
    ): PlaybackTrack {
        if (dto.segments.isEmpty()) {
            val kept = previous?.takeIf { it.kind == kind && it.id == itag.toString() } ?: contract("track has no segments")
            val sentToTheEnd = kept.endPositionUs >= ending.durationUs - END_TOLERANCE_US
            if (!ending.keepsTracks && !sentToTheEnd) contract("track has no segments")
            return kept
        }
        return try {
            PlaybackTrack(
                kind = kind,
                id = itag.toString(),
                mimeType = dto.mime,
                initializationUrl = resolve(dto.initUrl, session, itag),
                segments = dto.segments.map {
                    PlaybackSegment(resolve(it.url, session, itag), it.startMs * MICROS_PER_MILLI, it.durationMs * MICROS_PER_MILLI)
                },
            )
        } catch (failure: IllegalArgumentException) {
            contract("track is inconsistent")
        }
    }

    private fun resolve(path: String, session: SabrSession, itag: Int): String {
        val url = apiBase.resolve(path) ?: contract("media address is invalid")
        val expectedPrefix = "${apiBase.encodedPath}sabr/playback/${session.sessionId}/$itag/"
        if (url.scheme != apiBase.scheme || url.host != apiBase.host || url.port != apiBase.port) contract("media address leaves the instance")
        if (!url.encodedPath.startsWith(expectedPrefix)) contract("media address is outside the session")
        if (url.queryParameter("generation") != session.generation.toString()) contract("media address carries another generation")
        return url.toString()
    }

    private fun contract(message: String): Nothing =
        throw ApiException(ApiFailure(FailureCategory.Contract, null, "sabr_contract", message, null))

    private companion object {
        const val MICROS_PER_MILLI = 1_000L
        const val END_TOLERANCE_US = 100_000L
    }
}
