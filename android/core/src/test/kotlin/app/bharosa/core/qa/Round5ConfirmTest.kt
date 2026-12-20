package app.bharosa.core.qa

import app.bharosa.core.Confirm
import app.bharosa.core.voice.HoldToTalk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Tester round 5: the yes to the new tasks' questions ("Shall I open the phone with your son's number?"), and hold to talk. */
class Round5ConfirmTest {
    @Test fun noInsideAYesWinsForTheNewQuestions() {
        for (s in listOf("yes but don't call", "haan, nahi, mat lagao", "avunu vaddu", "ok wait", "sare, aagu", "haan ruko",
            "yes no", "हाँ नहीं", "అవును కాదు వద్దు"))
            assertEquals(Confirm.Answer.NO, Confirm.read(s), s)
        for (s in listOf("yes", "haan ji", "అవునండి", "sare", "ok"))
            assertEquals(Confirm.Answer.YES, Confirm.read(s), s)
        for (s in listOf("call my daughter instead", "5 minutes", "who is this", "yes?"))
            assertEquals(false, Confirm.read(s) == Confirm.Answer.YES, s)
    }

    @Test fun holdToTalkEdges() {
        val h = HoldToTalk()
        assertEquals(listOf(HoldToTalk.Act.HUSH, HoldToTalk.Act.START), h.down(1_000, listening = false, speaking = true))
        assertEquals(HoldToTalk.Act.SEND, h.up(1_000 + HoldToTalk.HOLD_MS), "exactly the hold time is a hold")
        assertEquals(emptyList(), h.down(1_000 + HoldToTalk.HOLD_MS + 10, false, false), "a bounce right after release")
        assertNull(h.up(2_000), "no press, nothing to release")
        assertEquals(listOf(HoldToTalk.Act.START), h.down(3_000, false, false))
        assertEquals(HoldToTalk.Act.KEEP, h.cancel(3_100), "a cancelled short tap keeps listening")
        assertEquals(emptyList(), h.down(4_000, listening = true, speaking = false))
        assertNull(h.cancel(5_000), "already listening: a cancel changes nothing")
    }
}
