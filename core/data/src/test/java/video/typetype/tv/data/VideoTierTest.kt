package video.typetype.tv.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoTierTest {
    @Test
    fun aWideFilmIsNamedAfterItsWidth() {
        assertEquals(2160, VideoTier.of(3840, 1608))
        assertEquals(1440, VideoTier.of(2560, 1072))
        assertEquals(1080, VideoTier.of(2048, 858))
        assertEquals(1080, VideoTier.of(1920, 804))
        assertEquals(720, VideoTier.of(1280, 536))
        assertEquals(480, VideoTier.of(854, 358))
    }

    @Test
    fun aStandardOrTallPictureIsNamedAfterItsShortSide() {
        assertEquals(2160, VideoTier.of(3840, 2160))
        assertEquals(1080, VideoTier.of(1080, 1920))
        assertEquals(1080, VideoTier.of(1440, 1080))
        assertEquals(720, VideoTier.of(960, 720))
    }

    @Test
    fun anUnknownWidthKeepsTheHeight() {
        assertEquals(1080, VideoTier.of(0, 1080))
        assertEquals(0, VideoTier.of(0, 0))
    }
}
