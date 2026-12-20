package app.bharosa.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PreviewSizeTest {
    @Test fun aPhoneScreenshotIsHalved() {
        assertEquals(2, PreviewSize.sample(1080, 2400))
        assertEquals(1, PreviewSize.sample(720, 1280))
    }

    @Test fun sampleBringsTheLongSideUnderTheMax() {
        assertEquals(1, PreviewSize.sample(1000, 800))
        assertEquals(1, PreviewSize.sample(1440, 1080))
        assertEquals(2, PreviewSize.sample(1441, 1080))
        assertEquals(4, PreviewSize.sample(4000, 3000))      // 12 MP
        assertEquals(8, PreviewSize.sample(8160, 6120))      // 50 MP
        assertEquals(16, PreviewSize.sample(16320, 12240))   // 200 MP
        for ((w, h) in listOf(4000 to 3000, 3000 to 4000, 8160 to 6120, 12000 to 9000, 50_000 to 10)) {
            val s = PreviewSize.sample(w, h)
            assertTrue(maxOf(w, h) / s <= PreviewSize.MAX_SIDE, "$w x $h / $s")
            // 4 bytes a pixel, under the canvas's 100 MB limit with room to spare.
            assertTrue((w / s).toLong() * (h / s) * 4 < 100L * 1024 * 1024)
        }
    }

    @Test fun unknownSizeIsZero() {
        assertEquals(0, PreviewSize.sample(0, 0))
        assertEquals(0, PreviewSize.sample(-1, 500))
    }
}
