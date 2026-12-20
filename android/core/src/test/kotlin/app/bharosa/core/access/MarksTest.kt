package app.bharosa.core.access

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CursorIdleTest {
    @Test fun rocksSmoothlyAcrossTheLoopAndResetsWhenHidden() {
        val idle = CursorIdle()
        assertEquals(0f, idle.angle(0), 0f)
        assertEquals(-3.5f, idle.angle(1200), .001f)
        assertEquals(3.5f, idle.angle(3600), .001f)
        for (ms in 500L..5300L) {
            assertTrue(abs(idle.angle(ms)) < 4f)
            assertTrue(abs(idle.angle(ms) - idle.angle(ms - 1)) < .007f)
        }
        idle.move(5000, 200)
        idle.reset()
        assertEquals(0f, idle.angle(0), 0f)
        assertEquals(CursorIdle().angle(600), idle.angle(600))
    }

    @Test fun glidesEaseOutAndBackEvenWhenInterrupted() {
        val idle = CursorIdle()
        idle.move(550, 200)
        assertEquals(CursorIdle().angle(625) * .5f, idle.angle(625), .001f)
        idle.move(625, 190)
        assertEquals(0f, idle.angle(700), 0f)
        assertEquals(0f, idle.angle(1000), 0f)
        assertEquals(CursorIdle().angle(2120), idle.angle(2120), .001f)
    }

    @Test fun reducedMotionNeverRocks() {
        val idle = CursorIdle(reduced = true)
        for (ms in 0L..9600L step 37) assertEquals(0f, idle.angle(ms))
    }
}

class InkMarksTest {
    private val top = Box(10, 100, 200, 160)
    private val middle = Box(10, 300, 200, 360)
    private val bottom = Box(10, 500, 200, 560)
    private val overlappingTop = Box(50, 120, 250, 180)

    @Test fun aSingleCaptionStaysUntilCleared() {
        val marks = InkMarks<String>(supersededMs = 2500, maxCaptions = 2)
        marks.addCaption("first", top, 1000)
        assertNull(marks.nextExpiry())
        assertFalse(marks.prune(1_000_000))
        assertTrue(marks.clear()); assertTrue(marks.items().isEmpty()); assertFalse(marks.clear())
    }

    @Test fun aNewerCaptionStartsTheOlderOnesTimer() {
        val marks = InkMarks<String>(supersededMs = 2500, maxCaptions = 2)
        marks.addCaption("first", top, 0)
        marks.addCaption("second", middle, 1000)
        assertEquals(3500L, marks.nextExpiry())
        assertFalse(marks.prune(3499)); assertTrue(marks.prune(3500))
        assertEquals(listOf("second"), marks.items())
        assertNull(marks.nextExpiry())
    }

    @Test fun overlappingAndExcessCaptionsGoWhileStrokesStay() {
        val marks = InkMarks<String>(supersededMs = 2500, maxCaptions = 2)
        marks.addStroke("box", 0)
        marks.addCaption("a", top, 100)
        marks.addCaption("a-overlap", overlappingTop, 200)
        assertEquals(listOf("box", "a-overlap"), marks.items())
        marks.addCaption("b", middle, 300)
        marks.addCaption("c", bottom, 400)
        assertEquals(listOf("box", "b", "c"), marks.items())
        assertEquals(2900L, marks.nextExpiry())
        assertTrue(marks.prune(2900))
        assertEquals(listOf("box", "c"), marks.items())
    }
}

class MarkShapesTest {
    @Test fun theArrowHeadOpensBackFromTheTip() {
        val head = MarkShapes.arrowHead(0f, 0f, 100f, 0f, 20f)
        assertEquals(2, head.size)
        for (s in head) {
            assertEquals(100f, s.x1); assertEquals(0f, s.y1)
            assertTrue(s.x2 < 100f, "behind the tip")
            assertEquals(20f, hypot(s.x2 - s.x1, s.y2 - s.y1), .01f)
        }
        assertTrue(head[0].y2 * head[1].y2 < 0, "one each side")
    }

    @Test fun cornerTicksSitOnTheFourCornersOutsideTheBox() {
        val t = MarkShapes.cornerTicks(Box(100, 200, 300, 260), pad = 8f, tick = 16f)
        assertEquals(8, t.size)
        val starts = t.map { it.x1 to it.y1 }.toSet()
        assertEquals(setOf(92f to 192f, 308f to 192f, 92f to 268f, 308f to 268f), starts)
    }

    @Test fun theArrowComesFromTheMiddleAndStopsOutsideTheTarget() {
        // A switch at the top right of a 1080 x 2400 screen.
        val target = Box(900, 300, 1040, 400)
        val a = MarkShapes.arrowTo(target, 1080, 2400, length = 160f, gap = 20f)
        assertTrue(a.ty > 400 || a.tx < 900, "tip outside the box: $a")
        assertTrue(a.fy > a.ty, "comes from below, toward the middle")
        assertTrue(a.fx in 0f..1080f && a.fy in 0f..2400f)
        // A target in the very middle still gets an arrow.
        val mid = MarkShapes.arrowTo(Box(500, 1150, 580, 1250), 1080, 2400, 100f, 10f)
        assertTrue(mid.fy > mid.ty)
    }
}
