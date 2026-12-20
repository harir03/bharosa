package app.bharosa.core.flow

import app.bharosa.core.Stage
import app.bharosa.core.Step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The words a list shows for each entry (title and status), in all three languages. */
class ActivityLogWordsTest {
    private val t0 = 1_766_200_000_000L
    private fun s(dt: Long, stage: Stage, text: String) = Step(t0 + dt, stage, text, 1.0, "en-IN").toJsonLine()

    private val log = listOf(
        s(0, Stage.HEARD, "Heard (voice): \"calls not ringing\""),
        s(1, Stage.PICKED, "Picked: CALLS_SILENT by keyword matcher (rung 3), score 2.00"),
        s(2, Stage.ANSWER, "YES (voice \"haan\")"),
        s(3, Stage.FIX, "Done: ringer 0 -> 5"),
        s(4, Stage.INFO, "Total: FIXED"),
        s(10, Stage.INFO, "Scam check: LIKELY_SCAM (score 5; asks you to share an OTP) · from a shared message"),
        s(20, Stage.HEARD, "Heard (voice): \"send money\""),
        s(21, Stage.PICKED, "Picked: no task fits; money, a bank or a code: Bharosa does not help with these"),
        s(22, Stage.INFO, "Total: ANSWERED"),
        s(30, Stage.INFO, "Trusted: prepared a WhatsApp message to son (Ravi); the person presses Send"),
    )

    private val entries = ActivityLog.parse(log.asSequence())

    private fun of(k: ActivityLog.Kind) = entries.first { it.kind == k }

    @Test fun aRecipeRowUsesItsLabelAndHowTheYesWasGiven() {
        val e = of(ActivityLog.Kind.CHANGED)
        val label = Words("Call ringing", "कॉल की घंटी", "కాల్ రింగ్")
        assertEquals(label, ActivityLog.title(e, label))
        assertEquals(ActivityLog.approvalWords(ActivityLog.Approval.SPOKEN), ActivityLog.status(e))
    }

    @Test fun rowsWithNoRecipeGetAKindTitleInEveryLanguage() {
        for (k in listOf(ActivityLog.Kind.WARNING, ActivityLog.Kind.REFUSED, ActivityLog.Kind.ASKED)) {
            val t = ActivityLog.title(of(k), null)
            val st = ActivityLog.status(of(k))
            for (w in listOf(t, st)) {
                assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank(), "$k: $w")
                assertTrue(w.hi != w.en && w.te != w.en, "$k: Hindi and Telugu are translated: $w")
            }
        }
    }

    @Test fun aChangePutBackLaterSaysSo() {
        val undone = entries.first { it.kind == ActivityLog.Kind.CHANGED }.copy(undone = true)
        assertTrue(ActivityLog.status(undone).en.contains("put back"))
    }
}
