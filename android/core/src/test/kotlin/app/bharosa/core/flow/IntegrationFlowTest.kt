package app.bharosa.core.flow

import app.bharosa.core.KeywordPicker
import app.bharosa.core.Ladder
import app.bharosa.core.Pick
import app.bharosa.core.Picker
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
 * A fake phone for the integration pass: per-recipe answers, undo, a delayed
 * verify that the test fires by hand, and a queue of yes/no questions.
 */
private class Phone(var lang: String = "en-IN") : FlowPort {
    var nanos = 0L
    val detect = mutableMapOf<RecipeId, Found>()
    val fixes = mutableMapOf<RecipeId, () -> Did>()
    val verifies = mutableMapOf<RecipeId, () -> Found?>()
    val undos = mutableMapOf<RecipeId, () -> Did?>()
    val delays = mutableMapOf<RecipeId, Long>()

    val calls = mutableListOf<String>()
    val said = mutableListOf<String>()
    val steps = mutableListOf<Step>()
    val summaries = mutableListOf<Summary>()
    var pendingAsk: ((Reply) -> Unit)? = null
    val timers = mutableListOf<Pair<Long, () -> Unit>>()

    private fun tick() { nanos += 5_000_000 }

    override fun langTag() = lang
    override fun wallMillis() = 1_700_000_000_000L + nanos / 1_000_000
    override fun monoNanos() = nanos
    override fun needsYes(id: RecipeId) = id.kind == RecipeId.Kind.FIX || id == RecipeId.SET_ALARM || id == RecipeId.CALENDAR_ADD
    override fun detect(id: RecipeId, slots: Map<String, String>): Found {
        calls += "detect $id"; tick()
        return detect[id] ?: Found(true, listOf("Task: $id"), Words("Shall I do $id?", "hi $id?", "te $id?"))
    }
    override fun fix(id: RecipeId, slots: Map<String, String>): Did {
        calls += "fix $id"; tick()
        return fixes[id]?.invoke() ?: Did(true, "$id done", Words("$id is done.", "$id हो गया।", "$id అయిపోయింది."))
    }
    override fun verify(id: RecipeId, slots: Map<String, String>): Found? {
        calls += "verify $id"; tick()
        return verifies[id]?.invoke()
    }
    override fun undo(id: RecipeId): Did? {
        calls += "undo $id"; tick()
        return undos[id]?.invoke()
    }
    override fun verifyDelayMs(id: RecipeId) = delays[id] ?: 0L
    override fun later(ms: Long, then: () -> Unit) { timers += ms to then }
    override fun say(text: String, then: () -> Unit) { said += text; tick(); then() }
    override fun askYes(then: (Reply) -> Unit) { calls += "ask"; pendingAsk = then }
    override fun stopAsking() { pendingAsk = null }
    override fun showButtons() { calls += "buttons" }
    override fun started(request: Int) {}
    override fun step(step: Step) { steps += step }
    override fun finished(summary: Summary) { summaries += summary }

    fun answer(text: String) {
        val cb = pendingAsk ?: error("no ask pending")
        pendingAsk = null
        nanos += 1_000_000_000
        cb(Reply.Spoken(text))
    }
    fun fireTimers() { val t = timers.toList(); timers.clear(); t.forEach { (ms, f) -> nanos += ms * 1_000_000; f() } }

    val last get() = summaries.last()
    fun texts(stage: Stage) = steps.filter { it.stage == stage }.map { it.text }
}

private val ALARM = Pick(RecipeId.SET_ALARM, mapOf("hour" to "20", "minute" to "0", "repeat" to "daily"), Rung.KEYWORDS, 3.0)
private val EVENT = Pick(RecipeId.CALENDAR_ADD, mapOf("day" to "FRIDAY", "title" to "eye doctor"), Rung.KEYWORDS, 3.0)
private val SLIDE9 = "Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday"

/** Picks both parts of slide 9 without the matcher, so these tests only test the flow. */
private fun both(port: Phone) = Flow(port, { _: String -> Chosen(listOf(ALARM, EVENT)) }, Unit)

class CompoundFlowTest {

    @Test fun bothYesRunsEachPartThenReadsBothBack() {
        val port = Phone()
        port.fixes[RecipeId.SET_ALARM] = { Did(true, "ACTION_SET_ALARM 20:00 daily: sent", Words("Alarm set for 8:00 PM every day.", "हर दिन रात 8 बजे का अलार्म लग गया।", "ప్రతి రోజు రాత్రి 8 అలారం పెట్టాను.")) }
        port.fixes[RecipeId.CALENDAR_ADD] = { Did(false, "ACTION_INSERT: calendar opened", Words("The calendar is open with eye doctor filled in. Tap Save.", "", ""), opened = true) }
        val flow = both(port)
        flow.heard(SLIDE9, "typed")

        assertEquals(listOf("detect SET_ALARM", "ask"), port.calls)
        port.answer("yes")
        assertEquals(listOf("detect SET_ALARM", "ask", "fix SET_ALARM", "verify SET_ALARM", "detect CALENDAR_ADD", "ask"), port.calls)
        assertTrue(flow.busy, "the second part is still waiting for its own yes")
        port.answer("haan")

        assertFalse(flow.busy)
        assertEquals(listOf("SET_ALARM", "CALENDAR_ADD"), port.last.parts.map { it.pick.recipe.name })
        assertEquals(listOf(Ending.DONE, Ending.OPENED_PAGE), port.last.parts.map { it.ending })
        assertEquals(Ending.MIXED, port.last.ending)
        assertEquals(RecipeId.SET_ALARM, port.last.pick?.recipe)
        assertTrue(port.texts(Stage.PICKED).single().startsWith("Picked 2 requests: SET_ALARM + CALENDAR_ADD"))
        assertEquals(listOf("Part 1 of 2", "Part 2 of 2"), port.texts(Stage.INFO).filter { it.startsWith("Part") }.map { it.take(11) })
        assertEquals(2, port.texts(Stage.ASK).size)
        assertEquals(
            "Here is what I did. 1. Alarm set for 8:00 PM every day. 2. The calendar is open with eye doctor filled in. Tap Save.",
            port.said.last(),
        )
        assertEquals("Total: MIXED", port.steps.last().text)
        assertEquals(1, port.summaries.size)
    }

    @Test fun bothDoneEndsDone() {
        val port = Phone()
        port.fixes[RecipeId.CALENDAR_ADD] = { Did(true, "saved", Words("Added.", "", "")) }
        both(port).heard(SLIDE9)
        port.answer("yes"); port.answer("yes")
        assertEquals(Ending.DONE, port.last.ending)
        assertEquals(listOf(true, true), port.last.parts.map { it.fixRan })
    }

    @Test fun firstYesSecondNo() {
        val port = Phone()
        both(port).heard(SLIDE9)
        port.answer("yes")
        port.answer("nahi")
        assertEquals(listOf("fix SET_ALARM"), port.calls.filter { it.startsWith("fix") })
        assertEquals(listOf(Ending.DONE, Ending.DECLINED), port.last.parts.map { it.ending })
        assertEquals(listOf(true, false), port.last.parts.map { it.fixRan })
        assertEquals(Ending.MIXED, port.last.ending)
        assertEquals("Here is what I did. 1. SET_ALARM is done. 2. Calendar: not done, as you said no.", port.said.last())
    }

    @Test fun firstFailsSecondStillAsksAndRuns() {
        val port = Phone()
        port.fixes[RecipeId.SET_ALARM] = { throw IllegalStateException("no clock app") }
        both(port).heard(SLIDE9)
        port.answer("yes")
        assertNotNull(port.pendingAsk, "the second part asks its own question after the first failed")
        assertTrue(port.texts(Stage.ERROR).single().startsWith("fix threw IllegalStateException"))
        port.answer("yes")
        assertEquals(listOf(Ending.ERROR, Ending.DONE), port.last.parts.map { it.ending })
        assertTrue(port.said.last().contains("1. Alarm: not done."))
        assertTrue(port.said.last().contains("2. CALENDAR_ADD is done."))
    }

    @Test fun readBackIsInTheChosenLanguage() {
        val port = Phone(lang = "hi-IN")
        both(port).heard(SLIDE9)
        port.answer("haan"); port.answer("nahi")
        assertEquals("मैंने यह किया। 1. SET_ALARM हो गया। 2. कैलेंडर: नहीं किया, आपने मना किया।", port.said.last())
    }

    @Test fun aNewRequestDropsTheRestOfACompound() {
        val port = Phone()
        val flow = both(port)
        flow.heard(SLIDE9)
        port.answer("yes")                       // alarm done, now asking about the calendar
        val stale = port.pendingAsk!!
        flow.heard("torch")                      // picks the same two again, but the old request is over
        assertEquals(Ending.CANCELLED, port.summaries.first().ending)
        stale(Reply.Spoken("yes"))
        assertEquals(listOf("fix SET_ALARM"), port.calls.filter { it.startsWith("fix") })
    }

    @Test fun singleRequestHasOnePartAndNoReadBack() {
        val port = Phone()
        Flow(port) { ALARM }.heard("alarm at 8 every night")
        port.answer("yes")
        assertEquals(Ending.DONE, port.last.ending)
        assertEquals(1, port.last.parts.size)
        assertTrue(port.texts(Stage.INFO).none { it.startsWith("Read back") || it.startsWith("Part") })
        assertEquals("SET_ALARM is done.", port.said.last())
    }

    @Test fun keywordLadderDrivesSlide9() {
        val port = Phone()
        Flow(port, Ladder.keywordsOnly()).heard(SLIDE9)
        port.answer("yes"); port.answer("yes")
        assertEquals(listOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD), port.last.parts.map { it.pick.recipe })
        assertEquals("daily", port.last.parts[0].pick.slots["repeat"])
        assertEquals("FRIDAY", port.last.parts[1].pick.slots["day"])
    }
}

class LadderInFlowTest {

    private class Crashing(override val rung: Rung) : Picker {
        var calls = 0
        override fun pick(text: String): Pick? { calls++; throw IllegalStateException("model not loaded") }
    }

    @Test fun traceShowsTheRungThatAnswered() {
        val port = Phone()
        Flow(port, Ladder.keywordsOnly()).heard("torch")
        val picked = port.texts(Stage.PICKED).single()
        assertTrue(picked.startsWith("Picked: TORCH_ON"), picked)
        assertTrue(picked.contains("Ladder: 1 on-device model: not in this build · 2 embedding picker: not in this build · 3 keyword matcher: answered ("), picked)
        assertFalse(picked.contains("big-button"), picked)
    }

    @Test fun hotPhoneSkipsTheModelRung() {
        val model = Crashing(Rung.MODEL)
        val port = Phone()
        Flow(port, Ladder(listOf(KeywordPicker(), model))) { true }.heard("torch")
        assertEquals(0, model.calls, "the model rung must not run when the phone is hot")
        val picked = port.texts(Stage.PICKED).single()
        assertTrue(picked.contains("Ladder (phone hot, heavy rungs skipped): 1 on-device model: skipped, phone hot · 2 embedding picker: not in this build · 3 keyword matcher: answered"), picked)
    }

    @Test fun coolPhoneTriesTheModelAndShowsItsFailure() {
        val model = Crashing(Rung.MODEL)
        val port = Phone()
        Flow(port, Ladder(listOf(model, KeywordPicker()))) { false }.heard("torch")
        assertEquals(1, model.calls)
        val picked = port.texts(Stage.PICKED).single()
        assertTrue(picked.contains("1 on-device model: failed: IllegalStateException ("), picked)
        assertTrue(picked.startsWith("Picked: TORCH_ON"), picked)
    }

    @Test fun nothingUnderstoodListsRungFour() {
        val port = Phone()
        Flow(port, Ladder.keywordsOnly()).heard("my grandson called")
        val picked = port.texts(Stage.PICKED).single()
        assertTrue(picked.contains("3 keyword matcher: no answer (") && picked.endsWith("4 big-button list: shown"), picked)
        assertEquals(Ending.NO_MATCH, port.last.ending)
        assertTrue("buttons" in port.calls)
    }
}

class VerifyTimingTest {

    @Test fun alarmVerifyWaitsThroughThePortThenReadsBack() {
        val port = Phone()
        port.delays[RecipeId.SET_ALARM] = 1500
        port.verifies[RecipeId.SET_ALARM] = { Found(false, listOf("Verify: PASS (next alarm 2026-12-17T20:00)"), Words("", "", "")) }
        val flow = Flow(port) { ALARM }
        flow.heard("alarm at 8")
        port.answer("yes")
        assertTrue(flow.busy)
        assertTrue(port.calls.none { it.startsWith("verify") }, "verify must wait for the timer")
        // The yes question's own time limit (review N1), then the alarm's read-back wait.
        assertEquals(listOf(Flow.ASK_LIMIT_MS, 1500L), port.timers.map { it.first })
        port.fireTimers()
        assertEquals(Ending.DONE, port.last.ending)
        assertEquals("(after a 1500 ms wait) PASS: Verify: PASS (next alarm 2026-12-17T20:00)", port.texts(Stage.VERIFY).single())
    }

    @Test fun aDelayedVerifyForADroppedRequestDoesNothing() {
        val port = Phone()
        port.delays[RecipeId.SET_ALARM] = 1500
        val flow = Flow(port) { ALARM }
        flow.heard("alarm at 8")
        port.answer("yes")
        flow.heard("alarm again")          // drops request 1 while its verify waits
        port.fireTimers()
        assertEquals(0, port.calls.count { it == "verify SET_ALARM" })
        assertEquals(Ending.CANCELLED, port.summaries.first().ending)
    }

    @Test fun cannotReadIsShownAsSuchAndSaysWhatVerifySays() {
        val port = Phone()
        port.verifies[RecipeId.SET_ALARM] = { Found(false, listOf("Verify: CANNOT READ (another alarm rings first at 06:00)"), Words("Another alarm rings before it.", "", "")) }
        Flow(port) { ALARM }.heard("alarm at 8")
        port.answer("yes")
        assertTrue(port.texts(Stage.VERIFY).single().startsWith("CANNOT READ: Verify: CANNOT READ"))
        assertEquals("Another alarm rings before it.", port.said.last())
        assertEquals(Ending.DONE, port.last.ending)
    }

    @Test fun openedPageIsReadBackWhenBharosaComesBack() {
        val port = Phone()
        port.fixes[RecipeId.DATA_SAVER] = { Did(false, "Opened DATA_SAVER page: true", Words("Turn off Data Saver.", "", ""), opened = true) }
        port.verifies[RecipeId.DATA_SAVER] = { Found(false, listOf("Verify: PASS (Data Saver off)"), Words("", "", "")) }
        val flow = Flow(port) { Pick(RecipeId.DATA_SAVER, emptyMap(), Rung.KEYWORDS, 2.0) }
        flow.heard("internet not working")
        port.answer("yes")
        assertEquals(Ending.OPENED_PAGE, port.last.ending)
        assertTrue(port.calls.none { it.startsWith("verify") })

        flow.back()                                      // a resume with no pause in between reads nothing
        assertTrue(port.calls.none { it.startsWith("verify") })
        flow.left()                                      // the Settings page is in front
        flow.back()                                      // the person comes back
        assertEquals(1, port.calls.count { it == "verify DATA_SAVER" })
        val v = port.steps.last()
        assertEquals(Stage.VERIFY, v.stage)
        assertEquals("After return to Bharosa (request 1, DATA_SAVER): PASS: Verify: PASS (Data Saver off)", v.text)
        assertNotNull(v.ms)
        flow.left(); flow.back()                         // read back once only
        assertEquals(1, port.calls.count { it == "verify DATA_SAVER" })
    }

    @Test fun backVerifyFailureAndCrashAreLogged() {
        val port = Phone()
        port.fixes[RecipeId.CALLS_SILENT] = { Did(false, "opened policy page", Words("Allow it.", "", ""), opened = true) }
        port.verifies[RecipeId.CALLS_SILENT] = { throw SecurityException("no access") }
        val flow = Flow(port) { Pick(RecipeId.CALLS_SILENT, emptyMap(), Rung.KEYWORDS, 2.0) }
        flow.heard("calls"); port.answer("yes")
        flow.left(); flow.back()
        assertEquals(Stage.ERROR, port.steps.last().stage)
        assertTrue(port.steps.last().text.endsWith("verify threw SecurityException: no access"))
    }
}

class UndoFlowTest {

    @Test fun spokenUndoAsksFirstThenPutsBackTheLastFix() {
        for (word in listOf("undo", "वापस करो", "వెనక్కి", "Undo!", "వెనక్కి చేయి")) {
            val port = Phone()
            port.undos[RecipeId.TORCH_ON] = { Did(true, "setTorchMode(0, false)", Words("The torch is off.", "", "")) }
            val flow = Flow(port) { t -> if (t == "torch") Pick(RecipeId.TORCH_ON, emptyMap(), Rung.KEYWORDS, 2.0) else null }
            flow.heard("torch")
            assertTrue(flow.canUndo)
            flow.heard(word)
            assertTrue(port.calls.none { it.startsWith("undo") }, "spoken undo waits for a yes: $word")
            assertEquals("ask", port.calls.last(), word)
            assertEquals("Shall I undo my last change (Torch)? Then the torch will go off.", port.said.last(), word)
            port.answer("yes")
            assertEquals(listOf("undo TORCH_ON"), port.calls.filter { it.startsWith("undo") }, word)
            assertEquals(Ending.UNDONE, port.last.ending, word)
            assertEquals(listOf("Spoken undo of TORCH_ON: asking for a yes first", "TORCH_ON: Done: setTorchMode(0, false)"), port.texts(Stage.UNDO), word)
            assertEquals("The torch is off.", port.said.last())
            assertFalse(flow.canUndo)
        }
    }

    @Test fun undoButtonUndoesACompoundInReverseOrder() {
        val port = Phone()
        port.undos[RecipeId.SET_ALARM] = { Did(false, "ACTION_SHOW_ALARMS: opened", Words("Here is the alarm list.", "", ""), opened = true) }
        port.undos[RecipeId.CALENDAR_ADD] = { null }
        val flow = both(port)
        flow.heard(SLIDE9); port.answer("yes"); port.answer("yes")
        flow.undo()
        assertEquals(listOf("undo CALENDAR_ADD", "undo SET_ALARM"), port.calls.filter { it.startsWith("undo") })
        assertEquals(listOf("CALENDAR_ADD: this task has no undo", "SET_ALARM: Opened page: ACTION_SHOW_ALARMS: opened"), port.texts(Stage.UNDO))
        assertEquals(Ending.MIXED, port.last.ending)
        assertEquals("Here is the alarm list.", port.said.last())
        assertEquals("Undo (tap)", port.texts(Stage.HEARD).last())
    }

    @Test fun undoOnlyTouchesPartsWhoseFixRan() {
        val port = Phone()
        val flow = both(port)
        flow.heard(SLIDE9); port.answer("yes"); port.answer("no")
        flow.heard("undo"); port.answer("yes")
        assertEquals(listOf("undo SET_ALARM"), port.calls.filter { it.startsWith("undo") })
    }

    @Test fun nothingToUndo() {
        val port = Phone()
        val flow = Flow(port) { Pick(RecipeId.CALLS_SILENT, emptyMap(), Rung.KEYWORDS, 2.0) }
        flow.undo()
        assertEquals(Ending.CANNOT_UNDO, port.last.ending)
        assertEquals(Flow.NOTHING_TO_UNDO.en, port.said.last())
        // a request that was declined changed nothing, so there is still nothing to undo
        flow.heard("calls"); port.answer("no")
        flow.heard("undo")
        assertTrue(port.calls.none { it.startsWith("undo") })
        assertEquals(Ending.CANNOT_UNDO, port.last.ending)
    }

    @Test fun undoTwiceUndoesOnce() {
        val port = Phone()
        port.undos[RecipeId.CALLS_SILENT] = { Did(true, "ringer normal -> silent", Words("Put back.", "", "")) }
        val flow = Flow(port) { t -> if (t == "calls") Pick(RecipeId.CALLS_SILENT, emptyMap(), Rung.KEYWORDS, 2.0) else null }
        flow.heard("calls"); port.answer("yes")
        flow.heard("undo"); port.answer("haan"); flow.heard("undo")
        assertEquals(1, port.calls.count { it.startsWith("undo") })
        assertEquals(listOf(Ending.FIXED, Ending.UNDONE, Ending.CANNOT_UNDO), port.summaries.map { it.ending })
    }

    @Test fun undoThatThrowsIsAnErrorNotACrash() {
        val port = Phone()
        port.undos[RecipeId.VOLUME_UP] = { throw SecurityException("refused") }
        val flow = Flow(port) { t -> if (t == "louder") Pick(RecipeId.VOLUME_UP, emptyMap(), Rung.KEYWORDS, 2.0) else null }
        flow.heard("louder")
        flow.heard("undo"); port.answer("yes")
        assertEquals(Ending.CANNOT_UNDO, port.last.ending)
        assertEquals(Flow.UNDO_CRASHED.en, port.said.last())
    }

    @Test fun undoWordsAreShortAndInThreeLanguages() {
        for (yes in listOf("undo", "undo it", "put it back", "वापस करो", "वापस कर दो", "wapas karo", "వెనక్కి", "వెనక్కి పెట్టు", "venakki"))
            assertTrue(UndoWords.isUndo(yes), yes)
        for (no in listOf("", "torch", "yes", "please could you bring the volume back up again now", "हाँ"))
            assertFalse(UndoWords.isUndo(no), no)
    }

    @Test fun undoDoesNotReachThePicker() {
        val port = Phone()
        Flow(port) { error("the picker must not run for undo") }.heard("undo")
        assertEquals(Ending.CANNOT_UNDO, port.last.ending)
        assertNull(port.last.pick)
    }

    @Test fun tappedRecipeCanBeUndone() {
        val port = Phone()
        port.undos[RecipeId.TORCH_ON] = { Did(true, "off", Words("Off.", "", "")) }
        val flow = Flow(port) { null }
        flow.tapped(RecipeId.TORCH_ON)
        flow.undo()
        assertEquals(Ending.UNDONE, port.last.ending)
    }

    @Test fun pendingAskIsDroppedByUndoAndNothingChanges() {
        val port = Phone()
        val flow = Flow(port) { t -> if (t == "calls") Pick(RecipeId.CALLS_SILENT, emptyMap(), Rung.KEYWORDS, 2.0) else null }
        flow.heard("calls")
        flow.heard("undo")
        assertEquals(listOf(Ending.CANCELLED, Ending.CANNOT_UNDO), port.summaries.map { it.ending })
        assertTrue(port.calls.none { it.startsWith("fix") || it.startsWith("undo") })
    }
}
