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

/** A phone that does what each test tells it to, and records what the flow asked of it. */
private class FakePort(var lang: String = "en-IN") : FlowPort {
    var nanos = 0L
    var detectResult: (RecipeId) -> Found = { Found(true, listOf("DND: ON"), Words("DND is on. Shall I turn it off?", "hi?", "te?")) }
    var fixResult: (RecipeId) -> Did = { Did(true, "DND off", Words("Done.", "हो गया।", "అయిపోయింది.")) }
    var verifyResult: (RecipeId) -> Found? = { Found(false, listOf("DND: off"), Words("", "", "")) }
    var yes: (RecipeId) -> Boolean = { it.kind == RecipeId.Kind.FIX }

    val calls = mutableListOf<String>()
    val said = mutableListOf<String>()
    val steps = mutableListOf<Step>()
    val summaries = mutableListOf<Summary>()
    var pendingAsk: ((Reply) -> Unit)? = null
    var buttonsShown = 0
    var stopAsks = 0
    /** This fake phone's own network counter (the app's is NetCalls). */
    val net = NetCounter()

    /** Each stage takes 5 ms on this fake phone. */
    private fun tick() { nanos += 5_000_000 }

    override fun langTag() = lang
    override fun wallMillis() = 1_700_000_000_000L + nanos / 1_000_000
    override fun monoNanos() = nanos
    override fun needsYes(id: RecipeId) = yes(id)
    override fun detect(id: RecipeId, slots: Map<String, String>): Found { calls += "detect $id"; tick(); return detectResult(id) }
    override fun fix(id: RecipeId, slots: Map<String, String>): Did { calls += "fix $id $slots"; tick(); return fixResult(id) }
    override fun verify(id: RecipeId, slots: Map<String, String>): Found? { calls += "verify $id"; tick(); return verifyResult(id) }
    override fun say(text: String, then: () -> Unit) { said += text; tick(); then() }
    override fun askYes(then: (Reply) -> Unit) { calls += "ask"; pendingAsk = then }
    override fun stopAsking() { stopAsks++; pendingAsk = null }
    override fun showButtons() { buttonsShown++ }
    override fun started(request: Int) { calls += "started $request" }
    override fun step(step: Step) { steps += step }
    override fun finished(summary: Summary) { summaries += summary }
    override fun cloudCalls() = net.total

    fun answer(reply: Reply) {
        val cb = pendingAsk ?: error("no ask pending")
        nanos += 2_000_000_000   // the person takes 2 s to answer
        cb(reply)
    }

    fun stages() = steps.map { it.stage }
    val last get() = summaries.last()
    val fixed get() = calls.any { it.startsWith("fix") }
}

private fun pickOf(id: RecipeId, slots: Map<String, String> = emptyMap()): (String) -> Pick? =
    { Pick(id, slots, Rung.KEYWORDS, 2.0, listOf("word")) }

class FlowTest {

    @Test fun yesPathFixesVerifiesAndSpeaks() {
        val port = FakePort()
        val flow = Flow(port, pickOf(RecipeId.CALLS_SILENT))
        flow.heard("calls not ringing", "typed")

        assertTrue(flow.busy)
        assertEquals(listOf("started 1", "detect CALLS_SILENT", "ask"), port.calls)
        assertFalse(port.fixed, "must not fix before the yes")
        port.answer(Reply.Spoken("haan"))

        assertFalse(flow.busy)
        assertEquals(
            listOf(Stage.HEARD, Stage.PICKED, Stage.DETECT, Stage.SPEAK, Stage.ASK, Stage.ANSWER,
                Stage.FIX, Stage.VERIFY, Stage.SPEAK, Stage.INFO),
            port.stages(),
        )
        assertEquals(listOf("DND is on. Shall I turn it off?", "Done."), port.said)
        assertEquals(Ending.FIXED, port.last.ending)
        assertTrue(port.steps.single { it.stage == Stage.VERIFY }.text.startsWith("PASS"))
        assertTrue(port.steps.single { it.stage == Stage.ANSWER }.text.startsWith("YES"))
        // durations: every timed stage has one, and the total covers the whole request
        for (s in listOf(Stage.PICKED, Stage.DETECT, Stage.ASK, Stage.FIX, Stage.VERIFY)) {
            assertNotNull(port.steps.first { it.stage == s }.ms, "$s has no duration")
        }
        assertEquals(5.0, port.steps.single { it.stage == Stage.DETECT }.ms)
        val total = port.steps.last()
        assertEquals("Total: FIXED", total.text)
        assertEquals(port.last.totalMs, total.ms)
        assertTrue(port.last.waitedMs >= 2000.0)
        assertTrue(port.last.totalMs > port.last.waitedMs)
        assertEquals(port.steps, port.last.steps)
        assertTrue(port.steps.all { it.cloudCalls == 0 && it.lang == "en-IN" })
    }

    @Test fun everyStepCarriesTheNetworkCallsSentSoFar() {
        val port = FakePort()
        val flow = Flow(port, pickOf(RecipeId.CALLS_SILENT))
        flow.note("cloud AI off")
        port.net.sent()                                   // the model's read of the sentence, before the flow hears it
        port.fixResult = { port.net.sent(); Did(true, "calls silent", Words("Done.", "हो गया।", "అయిపోయింది.")) }
        flow.heard("calls")
        port.answer(Reply.Tapped(Confirm.Answer.YES))
        flow.note("after")
        assertEquals(0, port.steps.first().cloudCalls)
        val byStage = port.steps.drop(1).dropLast(1)
        assertTrue(byStage.takeWhile { it.stage != Stage.FIX }.all { it.cloudCalls == 1 }, "${port.steps}")
        assertTrue(byStage.dropWhile { it.stage != Stage.FIX }.all { it.cloudCalls == 2 }, "${port.steps}")
        assertEquals(2, port.steps.last().cloudCalls)
        assertTrue(port.steps.last().toJsonLine().endsWith("\"cloudCalls\":2}"))
    }

    @Test fun theDefaultPortCountsTheAppsOwnCounter() {
        val bare = object : FlowPort {
            override fun langTag() = "en-IN"
            override fun wallMillis() = 0L
            override fun monoNanos() = 0L
            override fun needsYes(id: RecipeId) = false
            override fun detect(id: RecipeId, slots: Map<String, String>) = Found(true, emptyList(), Words("", "", ""))
            override fun fix(id: RecipeId, slots: Map<String, String>) = Did(true, "", Words("", "", ""))
            override fun verify(id: RecipeId, slots: Map<String, String>): Found? = null
            override fun say(text: String, then: () -> Unit) = then()
            override fun askYes(then: (Reply) -> Unit) {}
            override fun stopAsking() {}
            override fun showButtons() {}
            override fun started(request: Int) {}
            override fun step(step: Step) {}
            override fun finished(summary: Summary) {}
        }
        assertEquals(NetCalls.total, bare.cloudCalls())
    }

    @Test fun tappedYesAlsoFixes() {
        val port = FakePort()
        Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
        port.answer(Reply.Tapped(Confirm.Answer.YES))
        assertTrue(port.fixed)
        assertEquals(Ending.FIXED, port.last.ending)
        assertEquals("YES (tap)", port.steps.single { it.stage == Stage.ANSWER }.text)
    }

    @Test fun noNeverFixes() {
        for (reply in listOf(Reply.Spoken("nahi"), Reply.Spoken("vaddu"), Reply.Spoken("haan nahi"), Reply.Tapped(Confirm.Answer.NO))) {
            val port = FakePort()
            Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
            port.answer(reply)
            assertFalse(port.fixed, "fixed on $reply")
            assertEquals(Ending.DECLINED, port.last.ending, "$reply")
            assertEquals(Flow.SAID_NO.en, port.said.last())
        }
    }

    @Test fun unclearNeverFixes() {
        for (reply in listOf(Reply.Spoken("hmm what"), Reply.Spoken(""), Reply.Spoken(null))) {
            val port = FakePort()
            Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
            port.answer(reply)
            assertFalse(port.fixed, "fixed on $reply")
            assertEquals(Ending.UNCLEAR, port.last.ending, "$reply")
            assertEquals(Flow.SAID_UNCLEAR.en, port.said.last())
        }
    }

    @Test fun answeringTwiceActsOnce() {
        val port = FakePort()
        Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
        val cb = port.pendingAsk!!
        cb(Reply.Tapped(Confirm.Answer.NO))
        cb(Reply.Tapped(Confirm.Answer.YES))   // a late spoken "haan" after a tap on No
        assertFalse(port.fixed)
        assertEquals(1, port.summaries.size)
    }

    @Test fun noFaultOnlySaysSo() {
        val port = FakePort()
        port.detectResult = { Found(false, listOf("DND: off", "Ringer: normal"), Words("Sound for calls looks fine.", "", "")) }
        Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
        assertFalse(port.fixed)
        assertNull(port.pendingAsk)
        assertEquals(listOf("Sound for calls looks fine."), port.said)
        assertEquals(Ending.NO_FAULT, port.last.ending)
        assertEquals(listOf(Stage.HEARD, Stage.PICKED, Stage.DETECT, Stage.SPEAK, Stage.INFO), port.stages())
        assertTrue(port.steps.single { it.stage == Stage.DETECT }.text.endsWith("→ no fault"))
    }

    @Test fun noMatchShowsTheBigButtons() {
        val port = FakePort()
        Flow(port) { null }.heard("something about my grandson")
        assertEquals(1, port.buttonsShown)
        assertEquals(listOf(Flow.NOT_UNDERSTOOD.en), port.said)
        assertEquals(Ending.NO_MATCH, port.last.ending)
        assertTrue(port.calls.none { it.startsWith("detect") })
        assertTrue(port.steps.single { it.stage == Stage.PICKED }.text.contains("big-button list"))
    }

    @Test fun nothingHeardShowsTheBigButtons() {
        val port = FakePort()
        Flow(port, pickOf(RecipeId.TORCH_ON)).heard(null)
        Flow(port, pickOf(RecipeId.TORCH_ON)).heard("   ", "typed")
        assertEquals(2, port.buttonsShown)
        assertEquals(listOf(Ending.NOT_HEARD, Ending.NOT_HEARD), port.summaries.map { it.ending })
        assertTrue(port.calls.none { it.startsWith("detect") })
    }

    @Test fun tapOnTheBigButtonListRunsTheRecipe() {
        val port = FakePort()
        Flow(port) { error("picker must not run for a tap") }.tapped(RecipeId.CALLS_SILENT)
        assertTrue(port.steps.single { it.stage == Stage.PICKED }.text.contains("big-button list (rung 4)"))
        port.answer(Reply.Tapped(Confirm.Answer.YES))
        assertEquals(Ending.FIXED, port.last.ending)
        assertEquals(Rung.BUTTONS, port.last.pick?.rung)
    }

    @Test fun doRecipeGoesStraightToFix() {
        val port = FakePort()
        port.detectResult = { Found(true, listOf("Task: alarm at 6:00"), Words("", "", "")) }
        port.fixResult = { Did(true, "AlarmClock.ACTION_SET_ALARM 6:00: true", Words("Alarm set for 6:00.", "", "")) }
        port.verifyResult = { null }   // an intent: nothing to read back
        Flow(port, pickOf(RecipeId.SET_ALARM, mapOf("hour" to "6", "minute" to "0"))).heard("alarm at 6")
        assertNull(port.pendingAsk, "a Do recipe without needsYes must not ask")
        assertEquals(listOf("started 1", "detect SET_ALARM", "fix SET_ALARM {hour=6, minute=0}", "verify SET_ALARM"), port.calls)
        assertEquals(listOf("Alarm set for 6:00."), port.said)
        assertEquals(Ending.DONE, port.last.ending)
        assertEquals(listOf(Stage.HEARD, Stage.PICKED, Stage.DETECT, Stage.FIX, Stage.VERIFY, Stage.SPEAK, Stage.INFO), port.stages())
        assertTrue(port.steps.single { it.stage == Stage.VERIFY }.text.startsWith("No read-back"))
    }

    @Test fun doRecipeThatNeedsAYesWaitsForIt() {
        val port = FakePort()
        port.yes = { true }
        port.detectResult = { Found(true, listOf("Task: alarm daily 20:00"), Words("A daily alarm at 8 PM. Shall I set it?", "", "")) }
        port.verifyResult = { null }
        Flow(port, pickOf(RecipeId.SET_ALARM)).heard("BP tablet at 8 every night")
        assertFalse(port.fixed)
        port.answer(Reply.Spoken("yes"))
        assertEquals(Ending.DONE, port.last.ending)
    }

    @Test fun verifyFailIsSaidAndLogged() {
        val port = FakePort()
        port.verifyResult = { Found(true, listOf("DND: ON"), Words("", "", "")) }
        Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
        port.answer(Reply.Spoken("yes"))
        assertEquals(Ending.VERIFY_FAILED, port.last.ending)
        assertEquals("FAIL: DND: ON", port.steps.single { it.stage == Stage.VERIFY }.text)
        assertEquals(Flow.VERIFY_FAILED.en, port.said.last())
        assertFalse(port.said.contains("Done."), "must not say done when the check failed")
    }

    @Test fun openedPageSkipsVerify() {
        val port = FakePort()
        port.fixResult = { Did(false, "Notification policy access not granted: opened its Settings page", Words("Please allow Bharosa on this page.", "", ""), opened = true) }
        Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
        port.answer(Reply.Spoken("yes"))
        assertEquals(Ending.OPENED_PAGE, port.last.ending)
        assertTrue(port.calls.none { it.startsWith("verify") })
        assertTrue(port.steps.single { it.stage == Stage.VERIFY }.text.startsWith("Skipped"))
        assertEquals("Please allow Bharosa on this page.", port.said.last())
    }

    @Test fun fixThatCouldNotDoItSkipsVerify() {
        val port = FakePort()
        port.detectResult = { Found(true, listOf("Task: alarm at ?:00"), Words("", "", "")) }
        port.fixResult = { Did(false, "No hour heard", Words("Please say the time too.", "", "")) }
        Flow(port, pickOf(RecipeId.SET_ALARM)).heard("alarm")
        assertEquals(Ending.NOT_DONE, port.last.ending)
        assertTrue(port.calls.none { it.startsWith("verify") })
    }

    @Test fun recipeThrowsInDetectNeverFixes() {
        val port = FakePort()
        port.detectResult = { throw SecurityException("no access") }
        Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
        assertFalse(port.fixed)
        assertEquals(Ending.ERROR, port.last.ending)
        assertEquals("detect threw SecurityException: no access", port.steps.single { it.stage == Stage.ERROR }.text)
        assertEquals(Flow.DETECT_CRASHED.en, port.said.last())
        assertEquals(1, port.summaries.size)
    }

    @Test fun recipeThrowsInFixOrVerifyEndsWithError() {
        val a = FakePort().apply { fixResult = { throw IllegalStateException("boom") } }
        Flow(a, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
        a.answer(Reply.Spoken("yes"))
        assertEquals(Ending.ERROR, a.last.ending)
        assertEquals(Flow.FIX_CRASHED.en, a.said.last())
        assertTrue(a.calls.none { it.startsWith("verify") })

        val b = FakePort().apply { verifyResult = { throw RuntimeException("read failed") } }
        Flow(b, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
        b.answer(Reply.Spoken("yes"))
        assertEquals(Ending.ERROR, b.last.ending)
        assertEquals(Flow.VERIFY_CRASHED.en, b.said.last())
    }

    @Test fun pickerThrowsFallsBackToButtons() {
        val port = FakePort()
        Flow(port) { throw IllegalArgumentException("model not loaded") }.heard("calls")
        assertEquals(Ending.NO_MATCH, port.last.ending)
        assertEquals(1, port.buttonsShown)
        assertTrue(port.stages().contains(Stage.ERROR))
    }

    @Test fun newRequestDropsAPendingAskWithoutFixing() {
        val port = FakePort()
        val flow = Flow(port, pickOf(RecipeId.CALLS_SILENT))
        flow.heard("calls")
        val stale = port.pendingAsk!!
        port.detectResult = { Found(false, listOf("ok"), Words("Looks fine.", "", "")) }
        flow.heard("calls again")
        assertEquals(1, port.stopAsks)
        assertEquals(listOf(Ending.CANCELLED, Ending.NO_FAULT), port.summaries.map { it.ending })
        stale(Reply.Spoken("yes"))           // the old ask answers late
        assertFalse(port.fixed, "a dropped request must not act on a late yes")
        assertEquals(2, port.summaries.size)
        assertEquals(listOf(1, 2), port.summaries.map { it.request })
    }

    @Test fun speaksInThePortsLanguage() {
        val port = FakePort(lang = "te-IN")
        Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("ఫోన్ మోగట్లేదు")
        port.answer(Reply.Spoken("అవును"))
        assertEquals(Ending.FIXED, port.last.ending)
        assertEquals(listOf("te?", "అయిపోయింది."), port.said)
        assertTrue(port.steps.all { it.lang == "te-IN" })
    }

    @Test fun blankQuestionFallsBackToShallI() {
        val port = FakePort()
        port.detectResult = { Found(true, listOf("fault"), Words("", "", "")) }
        Flow(port, pickOf(RecipeId.CALLS_SILENT)).heard("calls")
        assertEquals(listOf(Flow.SHALL_I.en), port.said)
    }

    @Test fun noteGoesWithTheRequestOrStandsAlone() {
        val port = FakePort()
        val flow = Flow(port, pickOf(RecipeId.CALLS_SILENT))
        flow.note("Text to speech ready")
        assertEquals(Stage.INFO, port.steps.single().stage)
        flow.heard("calls")
        flow.note("Listening (on-device recognizer, en-IN)")
        port.answer(Reply.Spoken("yes"))
        assertTrue(port.last.steps.any { it.text.startsWith("Listening") })
    }

    @Test fun liveTimerRunsOnlyWhileBusy() {
        val port = FakePort()
        val flow = Flow(port, pickOf(RecipeId.CALLS_SILENT))
        assertNull(flow.elapsedMs())
        flow.heard("calls")
        assertNotNull(flow.elapsedMs())
        port.answer(Reply.Spoken("no"))
        assertNull(flow.elapsedMs())
    }

    @Test fun matcherPickerWrapsTheKeywordMatcher() {
        val p = MatcherPicker.pick("alarm at 7:30")
        assertNotNull(p)
        assertEquals(RecipeId.SET_ALARM, p.recipe)
        assertEquals(Rung.KEYWORDS, p.rung)
        assertEquals(mapOf("hour" to "7", "minute" to "30"), p.slots)
        assertNull(MatcherPicker.pick("hello there"))
    }

    @Test fun matcherPickerDrivesTheFlowEndToEnd() {
        val port = FakePort()
        port.detectResult = { Found(true, listOf("Task: torch"), Words("", "", "")) }
        port.fixResult = { Did(true, "setTorchMode(0, true)", Words("The torch is on.", "", "")) }
        port.verifyResult = { null }
        Flow(port, MatcherPicker::pick).heard("torch")
        assertEquals(Ending.DONE, port.last.ending)
        assertTrue(port.steps.single { it.stage == Stage.PICKED }.text.startsWith("Picked: TORCH_ON by keyword matcher (rung 3)"))
    }
}
