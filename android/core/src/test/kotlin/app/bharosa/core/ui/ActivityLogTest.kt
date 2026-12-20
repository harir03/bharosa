package app.bharosa.core.ui

import app.bharosa.core.Stage
import app.bharosa.core.Step
import app.bharosa.core.flow.MeterSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActivityLogTest {
    private fun heard(t: Long, s: String) = Step(t, Stage.HEARD, "Heard (voice): \"$s\" · 210 ms").toJsonLine()
    private fun meter(t: Long, n: Int, recipe: String?, ending: String) =
        MeterSample(t, n, recipe, ending, 1234.5, 80, 79, 0, 0, 31.0, 31.5).toJsonLine()

    @Test fun newestFirstWithTheSentence() {
        val lines = listOf(
            heard(1, "calls not ringing"), Step(2, Stage.PICKED, "Picked: CALLS_SILENT").toJsonLine(), meter(3, 1, "CALLS_SILENT", "FIXED"),
            heard(4, "torch on karo"), meter(5, 2, "TORCH_ON", "DECLINED"),
        )
        val e = ActivityLog.parse(lines)
        assertEquals(listOf("TORCH_ON", "CALLS_SILENT"), e.map { it.recipe })
        assertEquals("calls not ringing", e[1].heard)
        assertTrue(e[1].changed)
        assertTrue(!e[0].changed)
        assertEquals(1234.5, e[1].totalMs)
    }

    @Test fun badLinesAndUnfinishedRequestsAreSkipped() {
        val lines = listOf("not json", heard(1, "hello"), "{\"meter\":true}", heard(2, "louder"), meter(3, 1, null, "NO_MATCH"), heard(4, "never finished"))
        val e = ActivityLog.parse(lines)
        assertEquals(1, e.size)
        assertEquals("louder", e[0].heard)
        assertNull(e[0].recipe)
    }

    @Test fun limitKeepsTheNewest() {
        val lines = (1..10).flatMap { listOf(heard(it * 10L, "r$it"), meter(it * 10L + 1, it, "TORCH_ON", "DONE")) }
        assertEquals(listOf("r10", "r9", "r8"), ActivityLog.parse(lines, limit = 3).map { it.heard })
    }

    @Test fun everyEndingHasAStatusInThreeLanguages() {
        for (e in app.bharosa.core.flow.Ending.entries) {
            val w = ActivityLog.status(e.name)
            assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank(), e.name)
        }
        assertEquals("You said no", ActivityLog.status("DECLINED").en)
    }
}
