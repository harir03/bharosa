package app.bharosa.core.setup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The guide says "tap Again … or Skip" and the setup screen labels its buttons with
 * PlanWords.AGAIN and PlanWords.SKIP, so what an older person hears is what the button says.
 */
class GuideLabelsTest {
    @Test fun notYetNamesTheButtonsByTheirLabels() {
        for (pick in listOf<(app.bharosa.core.fix.Tri) -> String>({ it.en }, { it.hi }, { it.te })) {
            val line = pick(PlanWords.NOT_YET)
            assertTrue(pick(PlanWords.AGAIN) in line, line)
            assertTrue(pick(PlanWords.SKIP) in line, line)
        }
    }

    @Test fun pictureLinesComeNumberedOnce() {
        val lines = PlanWords.accessPicture(false, "Bharosa")
        lines.forEachIndexed { i, t ->
            assertTrue(t.en.startsWith("${i + 1}. "), t.en)
            assertTrue(!t.en.startsWith("${i + 1}. ${i + 1}."), t.en)
        }
        assertEquals(5, lines.size)
    }
}
