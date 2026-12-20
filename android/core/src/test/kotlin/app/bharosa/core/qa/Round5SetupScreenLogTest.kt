package app.bharosa.core.qa

import app.bharosa.core.Stage
import app.bharosa.core.Step
import app.bharosa.core.check.ScamCheck
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.check.ScreenJudge
import app.bharosa.core.check.ScreenVerdict
import app.bharosa.core.entry.AssistNode
import app.bharosa.core.entry.AssistScreen
import app.bharosa.core.flow.ActivityLog
import app.bharosa.core.setup.ItemState
import app.bharosa.core.setup.OnboardingPlan
import app.bharosa.core.setup.Perm
import app.bharosa.core.setup.PhoneState
import app.bharosa.core.setup.PlanCmd
import app.bharosa.core.setup.PlanStep
import app.bharosa.core.setup.SetupId
import app.bharosa.core.setup.SetupItems
import app.bharosa.core.setup.StepState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tester round 5: onboarding with grants out of order, setup retry/timeout, private screens, a broken step log. */
class Round5SetupScreenLogTest {

    // ---- onboarding ---------------------------------------------------------------

    private fun phone(vararg g: Perm, cursor: Boolean = Perm.ACCESSIBILITY in g) = PhoneState(g.toSet(), emptySet(), cursor, 36)

    @Test fun grantsThatArriveOutOfOrderArePassedOverWithoutAWord() {
        val plan = OnboardingPlan()
        plan.begin(phone()); plan.languageChosen(phone())
        assertEquals(PlanStep.ACCESSIBILITY, plan.current)
        // While accessibility waits, the person allows contacts and the overlay elsewhere.
        plan.poll(phone(Perm.CONTACTS, Perm.OVERLAY))
        assertEquals(PlanStep.ACCESSIBILITY, plan.current, "a later grant does not move the current step")
        val t = plan.poll(phone(Perm.ACCESSIBILITY, Perm.CONTACTS, Perm.OVERLAY))
        assertEquals(PlanStep.MIC, plan.current)
        plan.primary(phone(Perm.ACCESSIBILITY, Perm.CONTACTS, Perm.OVERLAY))
        plan.poll(phone(Perm.ACCESSIBILITY, Perm.CONTACTS, Perm.OVERLAY, Perm.MIC))
        assertEquals(PlanStep.NOTIFICATIONS, plan.current)
        plan.skip(phone(Perm.ACCESSIBILITY, Perm.CONTACTS, Perm.OVERLAY, Perm.MIC))
        assertEquals(PlanStep.CALENDAR, plan.current)
        plan.skip(phone(Perm.ACCESSIBILITY, Perm.CONTACTS, Perm.OVERLAY, Perm.MIC))
        assertEquals(PlanStep.DND, plan.current, "contacts was granted earlier: passed over")
        assertEquals(StepState.GRANTED, plan.state(PlanStep.CONTACTS))
        assertTrue(t.cmds.any { it is PlanCmd.Say })
    }

    @Test fun aGrantForTheCurrentStepWhileStillOnTheIntroMovesOnWithoutBringBack() {
        val plan = OnboardingPlan(startAt = PlanStep.MIC)
        plan.begin(phone(Perm.ACCESSIBILITY))
        val t = plan.poll(phone(Perm.ACCESSIBILITY, Perm.MIC))
        assertFalse(t.cmds.any { it is PlanCmd.BringBack }, "Bharosa is already in front")
        assertEquals(PlanStep.NOTIFICATIONS, plan.current)
    }

    @Test fun everythingAlreadyGrantedGoesStraightToDownloads() {
        val all = Perm.entries.toTypedArray()
        val plan = OnboardingPlan()
        plan.begin(phone(*all)); plan.languageChosen(phone(*all))
        assertEquals(PlanStep.DOWNLOADS, plan.current)
    }

    @Test fun aPermissionTakenAwayAfterItWasPassedShowsOffInTheSummary() {
        val plan = OnboardingPlan(startAt = PlanStep.SUMMARY)
        plan.begin(phone(Perm.ACCESSIBILITY))
        val rows = plan.summary(phone(Perm.ACCESSIBILITY))
        assertFalse(rows.first { it.step == PlanStep.MIC }.on)
        assertTrue(PlanStep.MIC in plan.missingNeeded(phone(Perm.ACCESSIBILITY)))
    }

    @Test fun backPassesOverGrantedStepsButStopsAtASkippedOne() {
        val p = phone(Perm.ACCESSIBILITY, Perm.MIC)
        val plan = OnboardingPlan(startAt = PlanStep.NOTIFICATIONS)
        plan.begin(p)
        plan.skip(p)                                   // notifications skipped
        assertEquals(PlanStep.CALENDAR, plan.current)
        plan.back(p)
        assertEquals(PlanStep.NOTIFICATIONS, plan.current)
        plan.back(p)
        assertEquals(PlanStep.LANGUAGE, plan.current, "MIC and accessibility are on: passed over")
    }

    // ---- setup items: retry and time-outs (bug R5-10) --------------------------------------

    @Test fun aDownloadStillMovingIsNotTimedOut() {
        val s = SetupItems(listOf(SetupId.GEMMA))
        s.checked(SetupId.GEMMA, have = false, canGet = true, nowMs = 0)
        assertTrue(s.started(SetupId.GEMMA, 0))
        val limit = SetupItems.limitMs(SetupId.GEMMA)
        s.progress(SetupId.GEMMA, 50, 100, nowMs = limit - 1000)
        assertEquals(emptyList(), s.tick(limit + 1000), "moved a minute ago: still working")
        assertEquals(ItemState.WORKING, s[SetupId.GEMMA].state)
        s.progress(SetupId.GEMMA, 50, 100, nowMs = limit + 2000)   // no new bytes
        assertEquals(listOf(SetupId.GEMMA), s.tick(2 * limit), "stuck for the whole limit: timed out")
    }

    @Test fun retryAfterATimeOutAndAFoundFileEndsDone() {
        val s = SetupItems(listOf(SetupId.SPEECH_TE))
        s.checked(SetupId.SPEECH_TE, have = false, canGet = true, nowMs = 0)
        s.started(SetupId.SPEECH_TE, 0)
        assertEquals(listOf(SetupId.SPEECH_TE), s.tick(SetupItems.limitMs(SetupId.SPEECH_TE) + 1))
        assertEquals(ItemState.FAILED, s[SetupId.SPEECH_TE].state)
        assertFalse(s.started(SetupId.SPEECH_TE, 1), "a failed item starts only after retry")
        assertTrue(s.retry(SetupId.SPEECH_TE))
        assertTrue(s.started(SetupId.SPEECH_TE, 2))
        assertEquals(2, s[SetupId.SPEECH_TE].tries)
        s.checked(SetupId.SPEECH_TE, have = true, canGet = false, nowMs = 3)
        assertEquals(ItemState.DONE, s[SetupId.SPEECH_TE].state)
        assertTrue(s.settled)
        assertFalse(s.retry(SetupId.SPEECH_TE), "nothing to retry when done")
    }

    @Test fun aLateFinishAfterSkipChangesNothingAndProgressIsClamped() {
        val s = SetupItems(listOf(SetupId.GEMMA))
        s.checked(SetupId.GEMMA, have = false, canGet = true, nowMs = 0)
        s.started(SetupId.GEMMA, 0)
        s.progress(SetupId.GEMMA, 150, 100)
        assertEquals(1f, s[SetupId.GEMMA].progress)
        s.progress(SetupId.GEMMA, 10, -1)
        assertNull(s[SetupId.GEMMA].progress, "unknown size: no percent")
        s.skip(SetupId.GEMMA)
        s.finished(SetupId.GEMMA, ok = true, nowMs = 5)
        assertEquals(ItemState.SKIPPED, s[SetupId.GEMMA].state)
    }

    // ---- private screens (bug R5-11) ----------------------------------------------------

    @Test fun aPasswordScreenIsNotReadAndGivesNoPicture() {
        val r = AssistScreen.read("com.bank", listOf(AssistNode(text = "Enter password"), AssistNode(className = "android.widget.EditText", inputType = 0x81)))
        assertTrue(r.privateScreen); assertNull(r.text); assertFalse(r.pictureOk)
        val v = ScreenJudge.blocked("com.bank", ScreenAsk.SCAM, app.bharosa.core.check.ScreenBlock.PRIVATE_SCREEN)
        assertEquals(ScreenVerdict.Level.CANNOT_READ, v.level)
        assertNull(v.text)
    }

    @Test fun aScreenShowingAnOtpIsCheckedForAScamButNeverPictured() {
        val r = AssistScreen.read("com.google.android.apps.messaging",
            listOf(AssistNode(text = "Your OTP is 482913. Share it with our agent to get your prize")))
        assertFalse(r.privateScreen)
        assertTrue(r.text != null, "the words are still checked for a scam")
        assertFalse(r.pictureOk, "a screen showing an OTP is never kept as a picture")
        val v = ScreenJudge.judge(r.pkg, ScreenAsk.SCAM, r.text, null, null, null)
        assertEquals(ScreenVerdict.Level.DANGER, v.level)
        assertFalse("482913" in v.say.en || "482913" in v.readout, "the code is never said or logged")
        assertTrue(AssistScreen.read("com.whatsapp", listOf(AssistNode(text = "Hello amma"))).pictureOk)
    }

    @Test fun aWithheldViewMakesThePrivateScreen() {
        val r = AssistScreen.read("com.x", listOf(AssistNode(text = "Hi"), AssistNode(blocked = true)))
        assertTrue(r.privateScreen); assertFalse(r.pictureOk)
    }

    // ---- the step log, broken -----------------------------------------------------------

    private val t0 = 1_766_200_000_000L
    private fun s(dt: Long, stage: Stage, text: String) = Step(t0 + dt, stage, text, 1.0, "te-IN").toJsonLine()

    @Test fun malformedLinesAreSkippedAndUnicodeSurvives() {
        val lines = listOf(
            "",
            "   ",
            "[1,2,3]",
            "{\"t\":\"yesterday\",\"stage\":\"FIX\",\"text\":\"Done: x\"}",
            "{\"t\":1,\"stage\":\"NOT_A_STAGE\",\"text\":\"Done: x\"}",
            "{\"t\":1,\"stage\":\"FIX\"}",
            "{\"t\":1,\"stage\":\"FIX\",\"text\":\"Done: half a li",
            s(0, Stage.HEARD, "Heard (voice): \"టార్చ్ ఆన్ చేయి \\\"ఇప్పుడే\\\" 🔦\""),
            s(1, Stage.PICKED, "Picked: TORCH_ON by keyword matcher (rung 3), score 2.00"),
            "{\"t\":${t0 + 2},\"stage\":\"ANSWER\",\"text\":\"YES (voice \\\"అవును\\\")\"",   // cut off: skipped
            s(3, Stage.FIX, "Done: torch on"),
            s(4, Stage.INFO, "Total: DONE"),
        )
        val e = ActivityLog.parse(lines.asSequence())
        assertEquals(1, e.size)
        assertEquals("TORCH_ON", e[0].recipe)
        assertTrue(e[0].heard!!.startsWith("టార్చ్ ఆన్"), e[0].heard)
        assertTrue("🔦" in e[0].heard!!)
        assertEquals(ActivityLog.Approval.NONE, e[0].approval, "the broken ANSWER line gives no yes")
    }

    @Test fun aLostHeardLineDoesNotGiveTheNextChangeTheOldWords() {
        val lines = listOf(
            s(0, Stage.HEARD, "Heard (voice): \"calls not ringing\""),
            s(1, Stage.PICKED, "Picked: CALLS_SILENT by keyword matcher (rung 3), score 2.00"),
            s(2, Stage.FIX, "Done: ringer 0 -> 5"),
            s(3, Stage.INFO, "Total: FIXED"),
            "{\"t\":${t0 + 60_000},\"stage\":\"HEARD\",\"text\":\"Heard (voice): \\\"torch",   // cut off
            s(60_001, Stage.PICKED, "Picked: TORCH_ON by keyword matcher (rung 3), score 2.00"),
            s(60_002, Stage.FIX, "Done: torch on"),
        )
        val e = ActivityLog.parse(lines.asSequence())
        assertEquals(2, e.size)
        assertNull(e[1].heard, "the words of the earlier request are not shown for this one")
        assertEquals("TORCH_ON", e[1].recipe)
    }

    @Test fun scamCheckReadoutNeverCarriesTheMessage() {
        val r = ScamCheck.check("URGENT: your account is blocked, share OTP 482913 and click bit.ly/xyz")
        assertFalse("482913" in r.readout)
        assertFalse("bit.ly" in ScamCheck.words(r).en)
    }
}
