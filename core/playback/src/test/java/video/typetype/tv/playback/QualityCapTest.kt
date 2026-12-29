package video.typetype.tv.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class QualityCapTest {
    @Test
    fun anExplicitQualityWinsOverTheDetectedScreenHeight() {
        assertEquals(2160, QualityCap.effective(requested = 2160, speedHeight = 1080, screenLines = 1080))
        assertEquals(1440, QualityCap.effective(requested = 1440, speedHeight = null, screenLines = 1080))
        assertEquals(720, QualityCap.effective(requested = 720, speedHeight = 2160, screenLines = 2160))
    }

    @Test
    fun autoCapsAtTheSmallerOfSpeedAndScreenHeight() {
        assertEquals(1080, QualityCap.effective(requested = null, speedHeight = null, screenLines = 1080))
        assertEquals(1080, QualityCap.effective(requested = null, speedHeight = 2160, screenLines = 1080))
        assertEquals(720, QualityCap.effective(requested = null, speedHeight = 720, screenLines = 2160))
        assertEquals(2160, QualityCap.effective(requested = null, speedHeight = 2160, screenLines = 2160))
    }

    @Test
    fun unknownSpeedAndScreenKeepNoCap() {
        assertEquals(Int.MAX_VALUE, QualityCap.effective(requested = null, speedHeight = null, screenLines = null))
    }
}
