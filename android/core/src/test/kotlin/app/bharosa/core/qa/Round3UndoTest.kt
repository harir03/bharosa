package app.bharosa.core.qa

import app.bharosa.core.Confirm
import app.bharosa.core.KeywordPicker
import app.bharosa.core.Ladder
import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.flow.Ending
import app.bharosa.core.flow.Flow
import app.bharosa.core.flow.Reply
import app.bharosa.core.flow.UndoWords
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tester round 3: the spoken undo gate (049065a), with the real ladder and the real yes rule. */
class Round3UndoTest {

    /** A phone where "my calls are not ringing" was fixed, so there is something to put back. */
    private fun fixedCalls(): Pair<QaPort, Flow> {
        val port = QaPort()
        val flow = Flow(port, Ladder(listOf(KeywordPicker())))
        flow.heard("my calls are not ringing")
        port.answer(Reply.Spoken("haan"))
        assertTrue(flow.canUndo)
        port.calls.clear()
        return port to flow
    }

    @Test fun negatedUndoNeverAsksAndNeverUndoes() {
        for (t in listOf("undo nahi karna", "don't undo", "venakki vaddu", "wapas mat", "venakki pettoddu", "వెనక్కి పెట్టొద్దు",
            "undo later", "undo kal")) {
            val (port, flow) = fixedCalls()
            flow.heard(t)
            assertFalse(port.undone, t)
            assertNull(port.pendingAsk, "\"$t\" asked a question")
            assertTrue(flow.canUndo, "\"$t\" lost the undo")
        }
    }

    @Test fun plainUndoAsksThenUndoesOnYes() {
        for (t in listOf("undo", "UNDO", "undo.", "undo please", "undo undo", "वापस", "पहले जैसा", "undo it now please bharosa")) {
            val (port, flow) = fixedCalls()
            flow.heard(t)
            assertFalse(port.undone, "\"$t\" undid before the yes")
            port.answer(Reply.Spoken("हाँ"))
            assertEquals(listOf("undo CALLS_SILENT"), port.calls.filter { it.startsWith("undo") }, t)
            assertEquals(Ending.UNDONE, port.summaries.last().ending, t)
            assertFalse(flow.canUndo, t)
        }
    }

    @Test fun mixedYesNoToTheUndoQuestionKeepsTheChange() {
        for (a in listOf("haan... nahin", "అవును... వద్దు", "ha ha", "", "undo")) {
            val (port, flow) = fixedCalls()
            flow.heard("undo")
            port.answer(Reply.Spoken(a))
            assertFalse(port.undone, "\"$a\"")
            assertTrue(flow.canUndo, "\"$a\" should leave the Undo button working")
        }
    }

    /** Undo asked, then a new request instead of an answer: the undo is dropped, the new request runs, and undo then names the new change. */
    @Test fun undoThenANewRequest() {
        val (port, flow) = fixedCalls()
        flow.heard("undo")
        val late = port.pendingAsk!!
        flow.heard("set an alarm at 7")
        assertEquals(Ending.CANCELLED, port.summaries.last().ending)
        port.answer(Reply.Spoken("yes"))           // the alarm's own yes
        late(Reply.Spoken("yes"))                 // a late yes to the dropped undo question
        assertFalse(port.undone)
        assertTrue("fix SET_ALARM" in port.calls)
        flow.heard("undo")
        assertTrue(port.said.last().contains("Alarm"), port.said.last())
        assertFalse(port.said.last().contains("Call ringing"), port.said.last())
        port.answer(Reply.Tapped(Confirm.Answer.YES))
        assertEquals(listOf("undo SET_ALARM"), port.calls.filter { it.startsWith("undo") })
    }

    /** "undo" said as the answer to a fix question is not a yes, and does not start an undo either. */
    @Test fun undoAsTheAnswerToAFixQuestionDoesNothing() {
        val port = QaPort()
        val flow = Flow(port, Ladder(listOf(KeywordPicker())))
        flow.heard("my calls are not ringing")
        port.answer(Reply.Spoken("undo"))
        assertFalse(port.fixed)
        assertFalse(port.undone)
        assertEquals(Ending.UNCLEAR, port.summaries.last().ending)
        assertFalse(flow.canUndo)
    }

    /** A yes to a fix is used for that fix only; it never counts for a later undo question. */
    @Test fun aFixYesIsNotAnUndoYes() {
        val (port, flow) = fixedCalls()
        flow.heard("undo")
        assertTrue(port.pendingAsk != null)
        assertFalse(port.undone)
    }

    @Test fun aDeclinedRequestKeepsTheEarlierUndo() {
        val (port, flow) = fixedCalls()
        flow.heard("the letters are too small, I cannot read")
        port.answer(Reply.Spoken("no"))
        flow.heard("undo")
        assertTrue(port.said.last().contains("Call ringing"), port.said.last())
        port.answer(Reply.Spoken("ok"))
        assertEquals(listOf("undo CALLS_SILENT"), port.calls.filter { it.startsWith("undo") })
    }

    @Test fun aCompoundIsUndoneLastFirst() {
        val port = QaPort()
        val flow = Flow(port, Ladder(listOf(KeywordPicker())))
        flow.heard("calls are not ringing and set an alarm at 6")
        port.answer(Reply.Spoken("yes")); port.answer(Reply.Spoken("yes"))
        flow.heard("wapas karo")
        port.answer(Reply.Spoken("theek hai"))
        assertEquals(listOf("undo CALLS_SILENT", "undo SET_ALARM"), port.calls.filter { it.startsWith("undo") })
        flow.heard("undo")
        assertNull(port.pendingAsk)
        assertEquals(Ending.CANNOT_UNDO, port.summaries.last().ending)
    }

    @Test fun yesWordsBesideUndoAreNotAnUndo() {
        // Not an undo and not a recipe: the big-button list, nothing changed.
        for (t in listOf("undo haan", "haan undo", "ok undo", "yes undo")) {
            assertFalse(UndoWords.isUndo(t), t)
            assertNull(Matcher.match(t), t)
        }
    }

    /**
     * "undo the alarm", "undo the volume", "put the volume back" are not undo
     * (a recipe word is in them), so the matcher runs the recipe itself:
     * a new alarm, or the volume goes up again with no question.
     */
    @Ignore("BUG: \"undo the alarm\" gives SET_ALARM, \"undo the volume\" / \"put the volume back\" give VOLUME_UP (runs with no yes)")
    @Test fun undoNamingTheChangeIsNotThatChange() {
        for (t in listOf("undo the alarm", "undo the volume", "put the volume back")) {
            val got = Matcher.matchAll(t).map { it.recipe }
            assertTrue(RecipeId.SET_ALARM !in got && RecipeId.VOLUME_UP !in got, "\"$t\" gave $got")
        }
    }

    /** Hindi "na" after the verb is a polite "please": "undo karo na", "वापस करो ना". Not in FILLER, so no undo. */
    @Ignore("BUG (miss): \"undo karo na\" and \"वापस करो ना\" are not undo (big-button list instead)")
    @Test fun politeNaAfterUndoIsUndo() {
        assertTrue(UndoWords.isUndo("undo karo na"))
        assertTrue(UndoWords.isUndo("वापस करो ना"))
    }
}
