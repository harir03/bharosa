package app.bharosa.core.flow

import app.bharosa.core.Confirm
import app.bharosa.core.Pick
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung
import app.bharosa.core.Stage
import app.bharosa.core.Step
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActivityLogTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val t0 = 1_766_200_000_000L   // 20 Dec 2025, about 08:36 IST
    private fun s(dt: Long, stage: Stage, text: String) = Step(t0 + dt, stage, text, 1.0, "en-IN").toJsonLine()

    private val day = listOf(
        s(0, Stage.HEARD, "Heard (voice): \"calls not ringing\""),
        s(1, Stage.PICKED, "Picked: CALLS_SILENT by keyword matcher (rung 3), score 2.00"),
        s(2, Stage.ASK, "Waited for a yes"),
        s(3, Stage.ANSWER, "YES (voice \"haan\")"),
        s(4, Stage.FIX, "Done: ringer 0 -> 5"),
        s(5, Stage.INFO, "Total: FIXED"),
        "{\"t\":${t0 + 6},\"meter\":true,\"request\":1}",
        "not json at all",
        s(60_000, Stage.HEARD, "Heard (typed): \"whatsapp messages not coming\""),
        s(60_001, Stage.PICKED, "Picked: APP_NOTIFICATIONS {package=com.whatsapp} by keyword matcher (rung 3), score 2.00"),
        s(60_002, Stage.ANSWER, "YES (tap)"),
        s(60_003, Stage.FIX, "Opened page: WhatsApp notification settings"),
        s(60_004, Stage.INFO, "Total: OPENED_PAGE"),
        s(120_000, Stage.INFO, "Scam check: LIKELY_SCAM (score 5; asks you to share an OTP) · from a shared message · checklist only"),
        s(180_000, Stage.HEARD, "Heard (voice): \"send money to my bank\""),
        s(180_001, Stage.PICKED, "Picked: no task fits; money, a bank or a code: Bharosa does not help with these"),
        s(180_002, Stage.INFO, "Total: ANSWERED"),
        s(240_000, Stage.HEARD, "Heard (voice): \"torch\""),
        s(240_001, Stage.PICKED, "Picked: TORCH_ON by keyword matcher (rung 3), score 2.00"),
        s(240_002, Stage.FIX, "Done: torch on"),
        s(240_003, Stage.INFO, "Total: DONE"),
        s(250_000, Stage.INFO, "Trusted: prepared a WhatsApp message to son (Ravi); the person presses Send"),
    )

    @Test fun readsChangesApprovalsWarningsAndRefusals() {
        val e = ActivityLog.parse(day.asSequence())
        assertEquals(listOf(ActivityLog.Kind.CHANGED, ActivityLog.Kind.OPENED, ActivityLog.Kind.WARNING, ActivityLog.Kind.REFUSED, ActivityLog.Kind.CHANGED, ActivityLog.Kind.ASKED), e.map { it.kind })
        val calls = e[0]
        assertEquals("CALLS_SILENT", calls.recipe)
        assertEquals("ringer 0 -> 5", calls.what)
        assertEquals("calls not ringing", calls.heard)
        assertEquals(ActivityLog.Approval.SPOKEN, calls.approval)
        assertEquals("haan", calls.yesWords)
        assertEquals(ActivityLog.Approval.TAPPED, e[1].approval)
        assertEquals("WhatsApp notification settings", e[1].openTarget)
        assertTrue(e[2].what.startsWith("Scam check: LIKELY_SCAM"))
        assertFalse(" · " in e[2].what)
        assertEquals(ActivityLog.Approval.NONE, e[4].approval, "the torch needs no yes")
    }

    @Test fun onlyTheLastChangeCanBeUndoneWithinTheWindow() {
        val e = ActivityLog.parse(day.asSequence())
        assertNull(e[0].undoUntil, "an older request is no longer the one Undo puts back")
        val torch = e[4]
        assertEquals(t0 + 240_002 + ActivityLog.UNDO_WINDOW_MS, torch.undoUntil)
        assertTrue(torch.undoOpen(t0 + 250_000))
        assertFalse(torch.undoOpen(t0 + 240_002 + ActivityLog.UNDO_WINDOW_MS))
    }

    @Test fun undoMarksTheChangePutBack() {
        val lines = day + listOf(
            s(300_000, Stage.HEARD, "Undo (tap)"),
            s(300_001, Stage.UNDO, "TORCH_ON: Done: Undo: torch off"),
            s(300_002, Stage.INFO, "Total: UNDONE"),
        )
        val e = ActivityLog.parse(lines.asSequence())
        val torch = e.first { it.kind == ActivityLog.Kind.CHANGED && it.recipe == "TORCH_ON" }
        assertTrue(torch.undone)
        assertNull(torch.undoUntil)
        assertEquals(ActivityLog.Kind.UNDONE, e.last().kind)
        assertTrue(e.none { it.undoOpen(t0 + 300_010) })
    }

    @Test fun recipesWithNoUndoNeverOfferIt() {
        val lines = listOf(
            s(0, Stage.HEARD, "Heard (voice): \"route to hospital\""),
            s(1, Stage.PICKED, "Picked: NAVIGATE {place=hospital} by keyword matcher (rung 3), score 2.00"),
            s(2, Stage.ANSWER, "YES (typed \"ok\")"),
            s(3, Stage.FIX, "Done: maps opened"),
        )
        val e = ActivityLog.parse(lines.asSequence()).single()
        assertNull(e.undoUntil)
        assertEquals(ActivityLog.Approval.TYPED, e.approval)
    }

    @Test fun compoundRequestKeepsEachPartsRecipeAndBothCanBeUndone() {
        val lines = listOf(
            s(0, Stage.HEARD, "Heard (voice): \"torch and louder\""),
            s(1, Stage.PICKED, "Picked 2 requests: TORCH_ON + VOLUME_UP"),
            s(2, Stage.INFO, "Part 1 of 2: TORCH_ON by keyword matcher"),
            s(3, Stage.ANSWER, "YES (voice \"haan\")"),
            s(4, Stage.FIX, "Done: torch on"),
            s(5, Stage.INFO, "Part 2 of 2: VOLUME_UP by keyword matcher"),
            s(6, Stage.FIX, "Done: media 3 -> 9"),
            s(7, Stage.INFO, "Total: MIXED"),
        )
        val e = ActivityLog.parse(lines.asSequence())
        assertEquals(listOf("TORCH_ON", "VOLUME_UP"), e.map { it.recipe })
        assertEquals(ActivityLog.Approval.SPOKEN, e[0].approval)
        assertEquals(ActivityLog.Approval.NONE, e[1].approval, "the second part had no yes of its own")
        assertTrue(e.all { it.undoUntil != null })
    }

    @Test fun todayKeepsOnlyThisLocalDayNewestFirst() {
        val yesterday = s(-24 * 3_600_000L, Stage.FIX, "Done: old")
        val e = ActivityLog.parse((listOf(yesterday) + day).asSequence())
        val today = ActivityLog.today(e, t0 + 300_000, zone)
        assertEquals(6, today.size)
        assertEquals(ActivityLog.Kind.ASKED, today.first().kind)
        assertTrue(today.zipWithNext().all { (a, b) -> a.atMillis >= b.atMillis })
    }

    @Test fun everyEntrySaysSomethingInEachLanguage() {
        for (e in ActivityLog.parse(day.asSequence())) {
            val w = ActivityLog.say(e, null, "10:30")
            assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank(), "$e")
        }
        for (a in ActivityLog.Approval.entries) assertFalse(ActivityLog.approvalWords(a).isBlank())
    }

    /** The real flow's lines, not hand-written ones: a yes, a fix, an undo. */
    @Test fun readsWhatTheFlowWrites() {
        val steps = mutableListOf<Step>()
        var ask: ((Reply) -> Unit)? = null
        var nanos = 0L
        val port = object : FlowPort {
            override fun langTag() = "en-IN"
            override fun wallMillis() = t0 + nanos / 1_000_000
            override fun monoNanos() = nanos
            override fun needsYes(id: RecipeId) = true
            override fun detect(id: RecipeId, slots: Map<String, String>) = Found(true, listOf("DND on"), Words("Shall I?", "?", "?"))
            override fun fix(id: RecipeId, slots: Map<String, String>) = Did(true, "DND off", Words("Done.", "हो गया।", "అయింది."))
            override fun verify(id: RecipeId, slots: Map<String, String>): Found? = null
            override fun undo(id: RecipeId) = Did(true, "Undo: DND on", Words("Put back.", "वापस।", "వెనక్కి."))
            override fun say(text: String, then: () -> Unit) { nanos += 1_000_000; then() }
            override fun askYes(then: (Reply) -> Unit) { ask = then }
            override fun stopAsking() { ask = null }
            override fun showButtons() {}
            override fun started(request: Int) {}
            override fun step(step: Step) { steps += step }
            override fun finished(summary: Summary) {}
        }
        val flow = Flow(port) { Pick(RecipeId.CALLS_SILENT, emptyMap(), Rung.KEYWORDS, 2.0) }
        flow.heard("calls not ringing")
        ask!!(Reply.Tapped(Confirm.Answer.YES))
        var e = ActivityLog.parse(steps.map { it.toJsonLine() }.asSequence())
        assertEquals(ActivityLog.Kind.CHANGED, e.single().kind)
        assertEquals("CALLS_SILENT", e.single().recipe)
        assertEquals(ActivityLog.Approval.TAPPED, e.single().approval)
        assertTrue(e.single().undoOpen(port.wallMillis()))
        flow.undo("tap")
        e = ActivityLog.parse(steps.map { it.toJsonLine() }.asSequence())
        assertTrue(e.first().undone)
        assertEquals(ActivityLog.Kind.UNDONE, e.last().kind)
    }
}

class FlowStopTest {
    private class Port : FlowPort {
        var ask: ((Reply) -> Unit)? = null
        var stopAsks = 0
        val fixes = mutableListOf<RecipeId>()
        val steps = mutableListOf<Step>()
        val ends = mutableListOf<Ending>()
        var pendingSay: (() -> Unit)? = null
        var holdSpeech = false
        override fun langTag() = "en-IN"
        override fun wallMillis() = 1L
        override fun monoNanos() = 1L
        override fun needsYes(id: RecipeId) = true
        override fun detect(id: RecipeId, slots: Map<String, String>) = Found(true, listOf("x"), Words("Shall I?", "?", "?"))
        override fun fix(id: RecipeId, slots: Map<String, String>): Did { fixes += id; return Did(true, "ok", Words("Done.", "-", "-")) }
        override fun verify(id: RecipeId, slots: Map<String, String>): Found? = null
        override fun say(text: String, then: () -> Unit) { if (holdSpeech) pendingSay = then else then() }
        override fun askYes(then: (Reply) -> Unit) { ask = then }
        override fun stopAsking() { stopAsks++ }
        override fun showButtons() {}
        override fun started(request: Int) {}
        override fun step(step: Step) { steps += step }
        override fun finished(summary: Summary) { ends += summary.ending }
    }

    private fun flow(p: Port) = Flow(p) { Pick(RecipeId.TORCH_ON, emptyMap(), Rung.KEYWORDS, 2.0) }

    @Test fun stopDropsAPendingYesAndALateYesChangesNothing() {
        val p = Port()
        val f = flow(p)
        f.heard("torch")
        assertTrue(f.busy)
        assertTrue(f.stop("voice"))
        assertFalse(f.busy)
        assertEquals(1, p.stopAsks)
        assertEquals(listOf(Ending.CANCELLED), p.ends)
        assertTrue(p.steps.any { it.stage == Stage.INFO && it.text.startsWith("Stopped (voice)") })
        p.ask!!(Reply.Tapped(Confirm.Answer.YES))
        assertTrue(p.fixes.isEmpty(), "a yes after Stop never acts")
    }

    @Test fun stopWhileSpeakingGoesNoFurther() {
        val p = Port().apply { holdSpeech = true }
        val f = flow(p)
        f.heard("torch")
        assertTrue(f.stop("button"))
        p.pendingSay!!()   // TextToSpeech reports the cut-off line as done
        assertNull(p.ask, "no question after Stop")
        assertTrue(p.fixes.isEmpty())
    }

    @Test fun stopWhenIdleIsFalse() {
        assertFalse(flow(Port()).stop())
    }
}
