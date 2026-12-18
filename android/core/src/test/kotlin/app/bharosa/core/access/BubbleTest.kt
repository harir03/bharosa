package app.bharosa.core.access

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BubbleTest {
    @Test fun tapOrDrag() {
        assertTrue(Bubble.isTap(3f, 4f, 120, 2f))
        assertFalse(Bubble.isTap(30f, 0f, 120, 2f), "moved: a drag")
        assertFalse(Bubble.isTap(0f, 0f, 900, 2f), "held: not a tap")
    }

    @Test fun snapsToTheNearerSide() {
        assertEquals(0, Bubble.snapX(100, 160, 1080))
        assertEquals(920, Bubble.snapX(700, 160, 1080))
    }

    @Test fun staysOnScreen() {
        assertEquals(0, Bubble.clampY(-50, 160, 2400))
        assertEquals(2240, Bubble.clampY(5000, 160, 2400))
        assertEquals(800, Bubble.clampY(800, 160, 2400))
    }
}
