package app.bharosa.core.flow

import app.bharosa.core.Confirm
import app.bharosa.core.Pick
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung
import app.bharosa.core.Stage
import app.bharosa.core.Step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Review B1 (docs/REVIEW_candidate-1.md): a negated or unrelated sentence must
 * never undo, and a spoken undo asks a yes first. Undo puts back the faulty
 * state (DND on, silent, small font), so it carries the same risk as a fix.
 */
class SpokenUndoTest {

    private class Phone : FlowPort {
        var nanos = 0L
        val calls = mutableListOf<String>()
        val said = mutableListOf<String>()
        val steps = mutableListOf<Step>()
        val summaries = mutableListOf<Summary>()
        var pendingAsk: ((Reply) -> Unit)? = null
        override fun langTag() = "en-IN"
        override fun wallMillis() = nanos / 1_000_000
        override fun monoNanos() = nanos
        override fun needsYes(id: RecipeId) = id.kind == RecipeId.Kind.FIX
        override fun detect(id: RecipeId, slots: Map<String, String>) = Found(true, listOf("fault"), Words("Shall I fix $id?", "", ""))
        override fun fix(id: RecipeId, slots: Map<String, String>): Did { calls += "fix $id"; return Did(true, "fixed", Words("Fixed.", "", "")) }
        override fun verify(id: RecipeId, slots: Map<String, String>) = Found(false, listOf("ok"), Words("", "", ""))
        override fun undo(id: RecipeId): Did { calls += "undo $id"; return Did(true, "put back", Words("Put back.", "", "")) }
        override fun say(text: String, then: () -> Unit) { said += text; nanos += 1_000_000; then() }
        override fun askYes(then: (Reply) -> Unit) { calls += "ask"; pendingAsk = then }
        override fun stopAsking() { pendingAsk = null }
        override fun showButtons() { calls += "buttons" }
        override fun started(request: Int) {}
        override fun step(step: Step) { steps += step }
        override fun finished(summary: Summary) { summaries += summary }
        fun reply(r: Reply) { val cb = pendingAsk!!; pendingAsk = null; cb(r) }
    }

    private val CALLS = Pick(RecipeId.CALLS_SILENT, emptyMap(), Rung.KEYWORDS, 2.0)

    /** A phone where "calls" was fixed (DND turned off), so there is something undo would put back. */
    private fun fixed(): Pair<Phone, Flow> {
        val port = Phone()
        val flow = Flow(port) { t -> if (t == "calls") CALLS else null }
        flow.heard("calls"); port.reply(Reply.Spoken("yes"))
        assertTrue(flow.canUndo)
        port.calls.clear()
        return port to flow
    }

    // The reviewer's probes: each one says "don't", or is about something else.
    private val notUndo = listOf(
        "don't undo", "do not undo", "undo nahi", "undo mat karo", "वापस मत करो", "वापस नहीं", "mat wapas karo",
        "venakki vaddu", "వెనక్కి వద్దు", "undo later", "wapas baad mein",
        "whatsapp वापस चालू करो", "whatsapp wapas chalu karo", "torch vapas karo",
        "ghar wapas le chalo", "call venakki cheyyi", "wapas aa gaya", "beta wapas aayega",
        "volume wapas badhao",
    )

    private val undo = listOf(
        "undo", "Undo!", "undo it", "undo that", "please undo the last change", "put it back", "put that back",
        "वापस करो", "वापस कर दो", "वापस कर दीजिए", "पहले जैसा कर दो", "wapas karo", "wapas kar do", "pehle jaisa karo",
        "వెనక్కి", "వెనక్కి చేయి", "వెనక్కి పెట్టు", "వెనక్కి పెట్టండి", "venakki", "venakki cheyyi", "venakki pettu",
    )

    @Test fun negatedOrUnrelatedSentencesAreNotUndo() {
        for (t in notUndo) assertFalse(UndoWords.isUndo(t), t)
    }

    @Test fun plainUndoInThreeLanguagesIsUndo() {
        for (t in undo) assertTrue(UndoWords.isUndo(t), t)
    }

    @Test fun anUndoIsNeverANoNorARecipe() {
        // The two checks the review asked for hold for every undo phrase.
        for (t in undo) {
            assertTrue(Confirm.read(t) != Confirm.Answer.NO, t)
            assertNull(app.bharosa.core.Matcher.match(t), t)
        }
    }

    @Test fun negatedOrUnrelatedSentencesNeverRunUndoInTheFlow() {
        for (t in notUndo) {
            val (port, flow) = fixed()
            flow.heard(t)
            assertTrue(port.calls.none { it.startsWith("undo") }, t)
            assertTrue(flow.canUndo, "the earlier fix can still be undone after: $t")
            assertTrue(port.steps.none { it.stage == Stage.UNDO }, t)
        }
    }

    @Test fun spokenUndoWaitsForASpokenYes() {
        val (port, flow) = fixed()
        flow.heard("वापस करो")
        assertEquals(listOf("ask"), port.calls)
        assertEquals("Shall I undo my last change (Call ringing)? Then calls will be silent again.", port.said.last())
        assertTrue(port.steps.any { it.stage == Stage.UNDO && it.text.contains("asking for a yes first") })
        port.reply(Reply.Spoken("haan"))
        assertEquals(listOf("ask", "undo CALLS_SILENT"), port.calls)
        assertEquals(Ending.UNDONE, port.summaries.last().ending)
        assertFalse(flow.canUndo)
    }

    @Test fun spokenUndoAcceptsATappedYes() {
        val (port, flow) = fixed()
        flow.heard("undo")
        port.reply(Reply.Tapped(Confirm.Answer.YES))
        assertEquals(listOf("ask", "undo CALLS_SILENT"), port.calls)
        assertEquals(Ending.UNDONE, port.summaries.last().ending)
    }

    @Test fun noOrUnclearOrSilenceAfterSpokenUndoChangesNothing() {
        for ((reply, ending) in listOf(
            Reply.Spoken("no") to Ending.DECLINED,
            Reply.Spoken("undo mat karo") to Ending.DECLINED,
            Reply.Tapped(Confirm.Answer.NO) to Ending.DECLINED,
            Reply.Spoken("hmm") to Ending.UNCLEAR,
            Reply.Spoken(null) to Ending.UNCLEAR,
        )) {
            val (port, flow) = fixed()
            flow.heard("undo")
            port.reply(reply)
            assertTrue(port.calls.none { it.startsWith("undo") }, reply.toString())
            assertEquals(ending, port.summaries.last().ending, reply.toString())
            assertTrue(flow.canUndo, "still undoable after $reply")
        }
    }

    @Test fun undoButtonStaysOneTap() {
        val (port, flow) = fixed()
        flow.undo("tap")
        assertEquals(listOf("undo CALLS_SILENT"), port.calls)
        assertEquals(Ending.UNDONE, port.summaries.last().ending)
    }

    @Test fun aNewRequestDropsThePendingUndoQuestion() {
        val (port, flow) = fixed()
        flow.heard("undo")
        flow.heard("calls")
        assertEquals(Ending.CANCELLED, port.summaries.last().ending)
        port.reply(Reply.Spoken("yes"))          // the yes belongs to the new request's question
        assertEquals(listOf("ask", "ask", "fix CALLS_SILENT"), port.calls)
    }

    @Test fun nothingToUndoAsksNothing() {
        val port = Phone()
        val flow = Flow(port) { null }
        flow.heard("undo")
        assertTrue(port.calls.none { it == "ask" })
        assertEquals(Ending.CANNOT_UNDO, port.summaries.last().ending)
    }

    @Test fun undoQuestionInThreeLanguagesNamesEveryPart() {
        val q = Flow.undoQuestion(listOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD))
        assertTrue(q.en.contains("Alarm, Calendar"), q.en)
        assertTrue(q.hi.contains("अलार्म, कैलेंडर"), q.hi)
        assertTrue(q.te.contains("అలారం, క్యాలెండర్"), q.te)
    }
}
