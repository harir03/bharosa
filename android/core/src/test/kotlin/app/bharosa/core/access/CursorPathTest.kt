package app.bharosa.core.access

import app.bharosa.core.access.CursorPath.Area
import app.bharosa.core.access.CursorPath.Facing
import app.bharosa.core.access.CursorPath.Pt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CursorPathTest {
    private val w = 1080
    private val h = 2400

    @Test fun tipTouchesTheTargetCentre() {
        val t = CursorPath.area(Box(100, 400, 300, 500))
        assertEquals(Pt(200f, 450f), CursorPath.tipFor(t, w, h))
        // In window coordinates: the window's own offset comes off first.
        assertEquals(Pt(200f, 370f), CursorPath.tipFor(CursorPath.area(Box(100, 400, 300, 500), 0f, 80f), w, h))
    }

    @Test fun tipStaysOnScreen() {
        assertEquals(Pt(1080f, 0f), CursorPath.tipFor(Area(1000f, -300f, 1400f, -100f), w, h))
        assertEquals(Pt(0f, 2400f), CursorPath.clamp(Pt(-5f, 9000f), w, h))
    }

    @Test fun firstAppearanceAndZeroGlideStartAtTheTarget() {
        val to = Pt(500f, 900f)
        assertEquals(0L, CursorPath.durationMs(null, to, reducedMotion = false))
        assertEquals(0L, CursorPath.durationMs(to, to, reducedMotion = false))
        assertEquals(to, CursorPath.at(null, to, 0L))
        assertEquals(to, CursorPath.at(Pt(1f, 1f), to, 0L, durationMs = 0L))
    }

    @Test fun reducedMotionJumps() {
        assertEquals(0L, CursorPath.durationMs(Pt(0f, 0f), Pt(500f, 900f), reducedMotion = true))
        assertEquals(CursorPath.GLIDE_MS, CursorPath.durationMs(Pt(0f, 0f), Pt(500f, 900f), reducedMotion = false))
    }

    @Test fun glideEasesOutAndLands() {
        val from = Pt(0f, 0f); val to = Pt(400f, 800f)
        assertEquals(from, CursorPath.at(from, to, 0L))
        val half = CursorPath.at(from, to, CursorPath.GLIDE_MS / 2)
        // Ease-out: past the half-way point by half the time.
        assertTrue(half.x > 200f && half.x < 400f, "x at half time: ${half.x}")
        assertEquals(half.x * 2, half.y, 0.01f)
        assertEquals(to, CursorPath.at(from, to, CursorPath.GLIDE_MS))
        assertEquals(to, CursorPath.at(from, to, 10_000L))
        // Never goes back the way it came.
        var last = -1f
        for (ms in 0L..CursorPath.GLIDE_MS step 15) { val x = CursorPath.at(from, to, ms).x; assertTrue(x >= last); last = x }
    }

    @Test fun easeEnds() {
        assertEquals(0f, CursorPath.ease(0f)); assertEquals(1f, CursorPath.ease(1f))
        assertEquals(1f, CursorPath.ease(3f)); assertEquals(0f, CursorPath.ease(-1f))
        assertTrue(CursorPath.ease(0.5f) > 0.5f)
    }

    @Test fun cursorMirrorsAtTheEdges() {
        assertEquals(Facing(1, 1), CursorPath.facing(Pt(500f, 900f), 60f, w, h))
        assertEquals(Facing(-1, 1), CursorPath.facing(Pt(1060f, 900f), 60f, w, h))
        assertEquals(Facing(1, -1), CursorPath.facing(Pt(500f, 2380f), 60f, w, h))
        val b = CursorPath.body(Pt(1060f, 2380f), 60f, Facing(-1, -1))
        assertEquals(Area(1000f, 2320f, 1060f, 2380f), b)
    }

    @Test fun pressPulseRunsOnce() {
        assertEquals(0f, CursorPath.press(0L))
        assertEquals(0.5f, CursorPath.press(CursorPath.PRESS_MS / 2)!!, 0.01f)
        assertNull(CursorPath.press(CursorPath.PRESS_MS))
        assertNull(CursorPath.press(-1L))
    }

    @Test fun bubbleGoesAboveWhenThereIsRoom() {
        val t = Area(400f, 1200f, 680f, 1320f)
        val tip = CursorPath.tipFor(t, w, h); val f = CursorPath.facing(tip, 60f, w, h)
        val p = CursorPath.bubble(t, tip, f, 60f, 800f, 200f, w, h, gap = 20f, minTop = 60f)
        assertEquals(980f, p.y)            // 1200 - 20 - 200
        assertEquals(140f, p.x)            // centred on the tip (540 - 400)
        val bubble = Area(p.x, p.y, p.x + 800f, p.y + 200f)
        assertFalse(bubble.overlaps(t)); assertFalse(bubble.overlaps(CursorPath.body(tip, 60f, f)))
    }

    @Test fun bubbleGoesBelowANearTopTargetAndClearsTheCursor() {
        val t = Area(40f, 80f, 200f, 160f)
        val tip = CursorPath.tipFor(t, w, h); val f = CursorPath.facing(tip, 60f, w, h)
        val p = CursorPath.bubble(t, tip, f, 60f, 800f, 200f, w, h, gap = 20f, minTop = 60f)
        assertEquals(0f, p.x)              // kept on screen at the left
        assertEquals(200f, p.y)            // under the cursor body (120 + 60) + 20
        val bubble = Area(p.x, p.y, p.x + 800f, p.y + 200f)
        assertFalse(bubble.overlaps(t)); assertFalse(bubble.overlaps(CursorPath.body(tip, 60f, f)))
    }

    @Test fun bubbleStaysOnScreenWhenNeitherSideFits() {
        // A target as tall as the screen: no side fits, the bubble is still fully on screen.
        val t = Area(0f, 100f, 1080f, 2300f)
        val tip = CursorPath.tipFor(t, w, h); val f = CursorPath.facing(tip, 60f, w, h)
        val p = CursorPath.bubble(t, tip, f, 60f, 1200f, 300f, w, h, gap = 20f, minTop = 60f)
        assertEquals(0f, p.x)
        assertTrue(p.y >= 60f && p.y + 300f <= h, "top ${p.y}")
    }
}
