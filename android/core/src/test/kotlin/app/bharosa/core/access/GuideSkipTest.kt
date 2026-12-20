package app.bharosa.core.access

import app.bharosa.core.fix.AppBattery
import app.bharosa.core.fix.AppBatteryState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The caption box's Again and Skip (UI draft 4) on a guide. */
class GuideSkipTest {
    private fun page(vararg rows: String): Screen {
        val nodes = mutableListOf(Node(className = "FrameLayout", box = Box(0, 0, 1080, 2400)), Node(text = "WhatsApp", parent = 0, box = Box(40, 120, 900, 200)))
        rows.forEachIndexed { i, label ->
            val top = 300 + i * 160
            val row = nodes.size
            nodes += Node(clickable = true, parent = 0, box = Box(0, top, 1080, top + 140))
            nodes += Node(text = label, parent = row, box = Box(40, top + 20, 800, top + 120))
        }
        return Screen("com.android.settings", WindowKind.APP, false, true, nodes)
    }

    private val want = AppBattery.guideWant(AppBatteryState("com.whatsapp", "WhatsApp", true, false))

    @Test fun again_says_the_step_on_screen_once_more_with_its_ring() {
        val g = GuideJob(want, 0)
        assertEquals(GuideNext.Wait, g.again())   // nothing shown yet
        val first = assertIs<GuideNext.Show>(g.onScreen(page("Notifications", "App battery usage"), 10))
        val again = assertIs<GuideNext.Show>(g.again())
        assertEquals(first.step, again.step)
        assertEquals(first.target, again.target)
        assertTrue(again.speak)
    }

    @Test fun skip_moves_on_and_never_points_back() {
        val g = GuideJob(want, 0)
        assertIs<GuideNext.Show>(g.onScreen(page("App battery usage"), 10))
        val s = assertIs<GuideNext.Show>(g.skip())
        assertEquals(1, s.step); assertNull(s.target); assertTrue(s.speak)
        // The skipped step's row is still on the page: it is not pointed at again.
        val after = assertIs<GuideNext.Show>(g.onScreen(page("App battery usage"), 20))
        assertEquals(1, after.step); assertNull(after.target)
    }

    @Test fun skipping_the_last_step_ends_without_counting_as_done() {
        val g = GuideJob(want, 0)
        g.onScreen(page("App battery usage"), 10)
        var n: GuideNext = g.skip()
        repeat(want.steps.size) { if (n !is GuideNext.End) n = g.skip() }
        val end = assertIs<GuideNext.End>(n)
        assertEquals(GuideEnd.CANCELLED, end.end)
        assertNotNull(g.end)
        assertEquals(GuideNext.Wait, g.skip())
    }
}
