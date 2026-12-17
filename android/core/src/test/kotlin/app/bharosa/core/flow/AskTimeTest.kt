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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Time limits on a pending yes (review N1) and on the Undo button (review
 * should-fix 5), the refused-request line, and the undo question's plain
 * words (review N2). The phone's clocks and its later() are driven by the test.
 */
class AskTimeTest {

    /** A phone whose clocks only move when the test says so, and whose later() waits for [advance]. */
    private class Clocked : FlowPort {
        var nanos = 0L
        /** Extra wall-clock offset, to model a wall clock that jumps (or a phone that slept). */
        var wallJumpMs = 0L
        val calls = mutableListOf<String>()
        val said = mutableListOf<String>()
        val steps = mutableListOf<Step>()
        val summaries = mutableListOf<Summary>()
        var pendingAsk: ((Reply) -> Unit)? = null
        var stopAsks = 0
        var buttons = 0
        /** Timers: due time in nanos, and what to run. Set [timersRun] false for a phone whose later() never fires. */
        private val timers = mutableListOf<Pair<Long, () -> Unit>>()
        var timersRun = true

        override fun langTag() = "en-IN"
        override fun wallMillis() = 1_766_000_000_000L + nanos / 1_000_000 + wallJumpMs
        override fun monoNanos() = nanos
        override fun needsYes(id: RecipeId) = id.kind == RecipeId.Kind.FIX || id == RecipeId.SET_ALARM
        override fun detect(id: RecipeId, slots: Map<String, String>): Found { calls += "detect $id"; return Found(true, listOf("fault"), Words("Shall I fix $id?", "", "")) }
        override fun fix(id: RecipeId, slots: Map<String, String>): Did { calls += "fix $id"; return Did(true, "fixed", Words("Fixed.", "", "")) }
        override fun verify(id: RecipeId, slots: Map<String, String>) = Found(false, listOf("ok"), Words("", "", ""))
        override fun undo(id: RecipeId): Did { calls += "undo $id"; return Did(true, "put back", Words("Put back.", "", "")) }
        override fun later(ms: Long, then: () -> Unit) { timers += (nanos + ms * 1_000_000) to then }
        override fun say(text: String, then: () -> Unit) { said += text; nanos += 1_000_000; then() }
        override fun askYes(then: (Reply) -> Unit) { calls += "ask"; pendingAsk = then }
        override fun stopAsking() { stopAsks++; pendingAsk = null }
        override fun showButtons() { buttons++ }
        override fun started(request: Int) {}
        override fun step(step: Step) { steps += step }
        override fun finished(summary: Summary) { summaries += summary }

        /** Moves both clocks on by [ms] and runs every timer now due. */
        fun advance(ms: Long) {
            nanos += ms * 1_000_000
            if (!timersRun) return
            val due = timers.filter { it.first <= nanos }
            timers.removeAll(due)
            due.forEach { it.second() }
        }
        /** The reply as the Activity would deliver it: through the callback it was given, even if the ask was hidden. */
        fun reply(cb: (Reply) -> Unit, r: Reply) = cb(r)
        val fixed get() = calls.any { it.startsWith("fix") }
        val undone get() = calls.any { it.startsWith("undo") }
        val last get() = summaries.last()
    }

    private fun pick(id: RecipeId) = Pick(id, emptyMap(), Rung.KEYWORDS, 2.0)
    private fun single(id: RecipeId): (String) -> Pick? = { pick(id) }

    // ---- N1: a pending yes runs out ---------------------------------------

    @Test fun silenceFor90SecondsEndsTheAskWithNothingChanged() {
        val port = Clocked()
        val flow = Flow(port, single(RecipeId.CALLS_SILENT))
        flow.heard("calls")
        val cb = port.pendingAsk!!
        port.advance(89_000)
        assertTrue(flow.busy, "must still wait at 89 s")
        assertNotNull(port.pendingAsk)
        port.advance(1_000)
        assertFalse(flow.busy)
        assertNull(port.pendingAsk, "Yes/No must be hidden")
        assertEquals(1, port.stopAsks)
        assertEquals(Flow.ASK_RAN_OUT.en, port.said.last())
        assertEquals("I'll leave it as it is. Ask me again any time.", Flow.ASK_RAN_OUT.en)
        assertEquals(Ending.UNCLEAR, port.last.ending)
        assertTrue(port.steps.any { it.stage == Stage.ANSWER && it.text.startsWith("UNCLEAR (no answer within 90 s") })
        // Someone taps Yes much later, on the old callback: nothing happens.
        port.advance(600_000)
        port.reply(cb, Reply.Tapped(Confirm.Answer.YES))
        assertFalse(port.fixed)
        assertEquals(1, port.summaries.size)
        assertFalse(flow.canUndo)
    }

    @Test fun aYesJustInsideTheLimitStillFixes() {
        val port = Clocked()
        Flow(port, single(RecipeId.CALLS_SILENT)).heard("calls")
        port.advance(89_000)
        port.reply(port.pendingAsk!!, Reply.Tapped(Confirm.Answer.YES))
        assertTrue(port.fixed)
        assertEquals(Ending.FIXED, port.last.ending)
        // Its timer fires later and does nothing.
        port.advance(10_000)
        assertEquals(1, port.summaries.size)
        assertEquals(0, port.stopAsks)
    }

    @Test fun aLateTapIsRefusedEvenIfTheTimerNeverFired() {
        for (reply in listOf(Reply.Tapped(Confirm.Answer.YES), Reply.Spoken("haan"))) {
            val port = Clocked().apply { timersRun = false }
            Flow(port, single(RecipeId.CALLS_SILENT)).heard("calls")
            port.advance(91_000)
            port.reply(port.pendingAsk!!, reply)
            assertFalse(port.fixed, "$reply")
            assertEquals(Ending.UNCLEAR, port.last.ending)
            assertEquals(Flow.ASK_RAN_OUT.en, port.said.last())
            assertEquals(1, port.stopAsks)
            assertTrue(port.steps.any { it.stage == Stage.ANSWER && it.text.contains("late") }, "$reply")
        }
    }

    @Test fun aWallClockJumpAlsoEndsTheAsk() {
        // The monotonic clock can stop while the phone sleeps; the wall clock still shows the time went by.
        val port = Clocked().apply { timersRun = false }
        Flow(port, single(RecipeId.CALLS_SILENT)).heard("calls")
        port.advance(2_000)
        port.wallJumpMs = 3_600_000
        port.reply(port.pendingAsk!!, Reply.Tapped(Confirm.Answer.YES))
        assertFalse(port.fixed)
        assertEquals(Ending.UNCLEAR, port.last.ending)
    }

    @Test fun theDefaultLaterDoesNotEndTheAskAtOnce() {
        // A port that keeps the default later() (runs at once): the ask must still wait for the person.
        val port = Clocked()
        val p = object : FlowPort by port {
            override fun later(ms: Long, then: () -> Unit) = then()
        }
        Flow(p, single(RecipeId.CALLS_SILENT)).heard("calls")
        assertNotNull(port.pendingAsk)
        assertEquals(0, port.stopAsks)
        port.advance(5_000)
        port.reply(port.pendingAsk!!, Reply.Spoken("yes"))
        assertTrue(port.fixed)
    }

    @Test fun anOldTimerNeverEndsANewerAsk() {
        val port = Clocked()
        val flow = Flow(port, single(RecipeId.CALLS_SILENT))
        flow.heard("calls")
        port.advance(1_000)
        port.reply(port.pendingAsk!!, Reply.Tapped(Confirm.Answer.NO))
        port.advance(60_000)
        flow.heard("calls")                    // a second ask, 61 s after the first
        port.advance(30_000)                   // the first ask's timer is due now
        assertNotNull(port.pendingAsk, "the newer ask must still be up")
        assertTrue(flow.busy)
        port.reply(port.pendingAsk!!, Reply.Tapped(Confirm.Answer.YES))
        assertTrue(port.fixed)
    }

    @Test fun aRunOutAskInACompoundDropsTheLaterParts() {
        val port = Clocked()
        val flow = Flow(port, { _: String -> Chosen(listOf(pick(RecipeId.SET_ALARM), pick(RecipeId.CALLS_SILENT))) }, Unit)
        flow.heard("alarm at 8 and calls not ringing")
        port.advance(90_000)
        assertFalse(flow.busy)
        assertFalse(port.fixed)
        assertEquals(1, port.calls.count { it == "ask" }, "the second part must not be asked: nobody is there")
        assertTrue(port.steps.any { it.stage == Stage.INFO && it.text.startsWith("Not asked: 1 later part(s) (CALLS_SILENT)") })
        assertEquals(Ending.UNCLEAR, port.last.ending)
    }

    @Test fun aRunOutUndoQuestionKeepsTheUndo() {
        val port = Clocked()
        val flow = Flow(port, single(RecipeId.CALLS_SILENT))
        flow.heard("calls"); port.reply(port.pendingAsk!!, Reply.Spoken("yes"))
        assertTrue(flow.canUndo)
        flow.heard("undo")
        val cb = port.pendingAsk!!
        port.advance(90_000)
        assertEquals(Ending.UNCLEAR, port.last.ending)
        port.reply(cb, Reply.Spoken("yes"))
        assertFalse(port.undone)
        assertTrue(flow.canUndo)
    }

    // ---- should-fix 5: the Undo button asks when the change is old ---------

    private fun fixedCalls(): Pair<Clocked, Flow> {
        val port = Clocked()
        val flow = Flow(port, single(RecipeId.CALLS_SILENT))
        flow.heard("calls"); port.reply(port.pendingAsk!!, Reply.Spoken("yes"))
        port.calls.clear()
        return port to flow
    }

    @Test fun undoButtonIsOneTapWithin30Minutes() {
        val (port, flow) = fixedCalls()
        port.advance(29 * 60_000L)
        flow.undo("tap")
        assertEquals(listOf("undo CALLS_SILENT"), port.calls)
        assertEquals(Ending.UNDONE, port.last.ending)
    }

    @Test fun undoButtonAsksAYesAfter30Minutes() {
        val (port, flow) = fixedCalls()
        port.advance(31 * 60_000L)
        flow.undo("tap")
        assertEquals(listOf("ask"), port.calls, "must ask before putting back an old change")
        assertEquals("Shall I undo my last change (Call ringing)? It was made more than 30 minutes ago. Then calls will be silent again.", port.said.last())
        assertTrue(port.steps.any { it.stage == Stage.UNDO && it.text.startsWith("Undo button of CALLS_SILENT: asking for a yes first (the change is more than 30 minutes old)") })
        port.reply(port.pendingAsk!!, Reply.Tapped(Confirm.Answer.YES))
        assertEquals(listOf("ask", "undo CALLS_SILENT"), port.calls)
        assertEquals(Ending.UNDONE, port.last.ending)
        assertFalse(flow.canUndo)
    }

    @Test fun anOldUndoDeclinedOrUnansweredChangesNothing() {
        for (answer in listOf<Reply?>(Reply.Tapped(Confirm.Answer.NO), Reply.Spoken("hmm"), null)) {
            val (port, flow) = fixedCalls()
            port.advance(45 * 60_000L)
            flow.undo("tap")
            if (answer != null) port.reply(port.pendingAsk!!, answer) else port.advance(90_000)
            assertFalse(port.undone, "$answer")
            assertTrue(flow.canUndo, "$answer")
        }
    }

    @Test fun undoButtonAsksWhenOnlyTheWallClockSays30MinutesPassed() {
        val (port, flow) = fixedCalls()
        port.wallJumpMs = 31 * 60_000L
        flow.undo("tap")
        assertEquals(listOf("ask"), port.calls)
    }

    @Test fun spokenUndoOfAnOldChangeSaysItIsOld() {
        val (port, flow) = fixedCalls()
        port.advance(31 * 60_000L)
        flow.heard("undo")
        assertTrue(port.said.last().contains("It was made more than 30 minutes ago."), port.said.last())
        assertTrue(port.steps.any { it.stage == Stage.UNDO && it.text.startsWith("Spoken undo of CALLS_SILENT") })
    }

    @Test fun theUndoAgeCountsFromTheLatestFix() {
        val (port, flow) = fixedCalls()
        port.advance(40 * 60_000L)
        flow.heard("calls"); port.reply(port.pendingAsk!!, Reply.Spoken("yes"))   // a fresh fix
        port.calls.clear()
        port.advance(60_000)
        flow.undo("tap")
        assertEquals(listOf("undo CALLS_SILENT"), port.calls)
    }

    // ---- a refused request ("don't turn on the torch") --------------------

    @Test fun aRefusedRequestSaysOkayAndChangesNothing() {
        val port = Clocked()
        val flow = Flow(port, { _: String -> Chosen(emptyList(), refused = true) }, Unit)
        flow.heard("don't turn on the torch")
        assertEquals(listOf("Okay, I won't change anything."), port.said)
        assertEquals(Ending.DECLINED, port.last.ending)
        assertEquals(0, port.buttons, "a refusal is understood: no big-button list")
        assertTrue(port.calls.none { it.startsWith("detect") || it.startsWith("fix") || it == "ask" })
        assertTrue(port.steps.any { it.stage == Stage.PICKED && it.text.startsWith("Picked: nothing; the request says not to do it") })
    }

    @Test fun anEmptyPickWithoutTheRefusedMarkStillShowsTheButtons() {
        val port = Clocked()
        Flow(port, { _: String -> Chosen(emptyList()) }, Unit).heard("blah")
        assertEquals(1, port.buttons)
        assertEquals(Ending.NO_MATCH, port.last.ending)
    }

    // ---- N2: the undo question says what will happen -----------------------

    @Test fun undoQuestionSaysWhatWillHappen() {
        val (port, flow) = fixedCalls()
        flow.heard("undo")
        assertEquals("Shall I undo my last change (Call ringing)? Then calls will be silent again.", port.said.last())
    }

    @Test fun everyRecipeHasAnUndoLineInThreeLanguages() {
        for (id in RecipeId.entries) {
            val w = UndoPreview.LINES[id]
            assertNotNull(w, "$id has no undo line")
            assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank(), "$id")
            assertTrue(w.en.first().isLowerCase() || w.en.startsWith("Do Not Disturb"), "$id: follows \"Then \"")
        }
    }

    @Test fun undoLinesNameTheEffect() {
        assertEquals("calls will be silent again", UndoPreview.line(RecipeId.CALLS_SILENT).en)
        assertTrue(UndoPreview.line(RecipeId.APP_NOTIFICATIONS).en.startsWith("Do Not Disturb will be on again"))
        assertEquals("the torch will go off", UndoPreview.line(RecipeId.TORCH_ON).en)
        assertTrue(UndoPreview.line(RecipeId.SET_ALARM).en.contains("delete the alarm yourself"))
        for (id in listOf(RecipeId.DATA_SAVER, RecipeId.CALENDAR_ADD, RecipeId.NAVIGATE)) {
            assertTrue(UndoPreview.line(id).en.contains("I can't"), "$id has no undo, and its line must say so")
        }
    }

    @Test fun undoQuestionListsEveryEffectInThreeLanguages() {
        val q = Flow.undoQuestion(listOf(RecipeId.CALLS_SILENT, RecipeId.TORCH_ON))
        assertEquals("Shall I undo my last change (Call ringing, Torch)? Then calls will be silent again and the torch will go off.", q.en)
        assertTrue(q.hi.contains(UndoPreview.line(RecipeId.CALLS_SILENT).hi + " और " + UndoPreview.line(RecipeId.TORCH_ON).hi), q.hi)
        assertTrue(q.te.contains(UndoPreview.line(RecipeId.CALLS_SILENT).te + ", " + UndoPreview.line(RecipeId.TORCH_ON).te), q.te)
        val three = UndoPreview.effects(listOf(RecipeId.CALLS_SILENT, RecipeId.TORCH_ON, RecipeId.VOLUME_UP)).en
        assertEquals("calls will be silent again, the torch will go off and the volume will go back down", three)
        val old = Flow.undoQuestion(listOf(RecipeId.TEXT_TOO_SMALL), old = true)
        assertEquals("Shall I undo my last change (Text size)? It was made more than 30 minutes ago. Then the letters will be small again.", old.en)
        assertTrue(old.hi.contains("30 मिनट"), old.hi)
        assertTrue(old.te.contains("30 నిమిషాల"), old.te)
    }

    // ---- tester bug 13: the polite "na" ------------------------------------

    @Test fun politeNaAtTheEndIsStillUndo() {
        for (t in listOf("undo karo na", "वापस करो ना", "wapas kar do na", "वापस कर दो ना", "undo kijiye na", "पहले जैसा कर दीजिए ना")) {
            assertTrue(UndoWords.isUndo(t), t)
        }
    }

    @Test fun naBeforeTheVerbOrAloneIsNotUndo() {
        for (t in listOf("undo na karo", "वापस ना करो", "wapas na karo", "undo na", "वापस ना", "na undo karo", "undo karo na na")) {
            assertFalse(UndoWords.isUndo(t), t)
        }
    }

    @Test fun politeNaUndoAsksAndRuns() {
        val (port, flow) = fixedCalls()
        flow.heard("वापस करो ना")
        assertEquals(listOf("ask"), port.calls)
        port.reply(port.pendingAsk!!, Reply.Spoken("haan"))
        assertEquals(listOf("ask", "undo CALLS_SILENT"), port.calls)
    }
}
