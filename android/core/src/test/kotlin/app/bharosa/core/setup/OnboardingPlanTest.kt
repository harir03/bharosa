package app.bharosa.core.setup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingPlanTest {
    private fun phone(vararg g: Perm, cursor: Boolean = Perm.ACCESSIBILITY in g, sdk: Int = 36, unavailable: Set<Perm> = emptySet()) =
        PhoneState(g.toSet(), unavailable, cursor, sdk)

    private inline fun <reified T : PlanCmd> app.bharosa.core.setup.Turn.cmd(): T? = cmds.filterIsInstance<T>().firstOrNull()

    @Test fun accessibilityComesRightAfterTheLanguageSoTheCursorWorksForEveryLaterStep() {
        val order = OnboardingPlan.STEPS
        assertEquals(PlanStep.LANGUAGE, order[0])
        assertEquals(PlanStep.ACCESSIBILITY, order[1])
        val later = order.filter { it.kind == PlanKind.DIALOG || it.kind == PlanKind.SETTINGS_PAGE }
        assertTrue(later.all { it.ordinal > PlanStep.ACCESSIBILITY.ordinal })
        assertTrue(PlanStep.TRUSTED_PEOPLE in order, "the trusted-people step keeps its place")
        assertEquals(PlanStep.SUMMARY, order.last())
        assertEquals("Step 2 of ${order.size}", PlanWords.counter(PlanStep.ACCESSIBILITY).en)
    }

    @Test fun languageThenAccessibilityWithThePictureGuideAndNoCursorYet() {
        val plan = OnboardingPlan()
        val p = phone()
        val t0 = plan.begin(p)
        assertEquals(PlanStep.LANGUAGE, t0.view.step); assertNull(t0.view.primary); assertFalse(t0.view.showBack)
        val t1 = plan.languageChosen(p)
        assertEquals(PlanStep.ACCESSIBILITY, t1.view.step)
        assertNotNull(t1.cmd<PlanCmd.Say>())
        assertEquals(5, t1.view.picture.size, "Android 13+ opens the accessibility list too: find, tap, turn on, Allow, back")
        assertTrue(t1.view.picture.first().en.startsWith("1. Find 'Bharosa'"))
        assertEquals(PlanWords.OPEN_SETTING, t1.view.primary)
        val open = assertNotNull(plan.primary(p).cmd<PlanCmd.Open>())
        assertEquals(PlanStep.ACCESSIBILITY, open.step)
        assertNull(open.guide, "no cursor before the service is on")
        assertTrue(open.highlight); assertFalse(open.hint); assertFalse(open.appInfo)
        assertEquals(Phase.AWAY, plan.phase)
    }

    @Test fun olderAndroidOpensTheSameListAndShowsTheFindStepsAndAHintWhenOverlayIsAllowed() {
        val plan = OnboardingPlan(startAt = PlanStep.ACCESSIBILITY)
        val p = phone(Perm.OVERLAY, sdk = 30)
        val t = plan.begin(p)
        assertEquals(5, t.view.picture.size)
        assertTrue(t.view.picture.first().en.startsWith("1. Find 'Bharosa'"))
        val open = assertNotNull(plan.primary(p).cmd<PlanCmd.Open>())
        assertTrue(open.highlight); assertTrue(open.hint)
    }

    /** N2: the page is the accessibility list on every version, so nothing may say "'Use Bharosa' at the top". */
    @Test fun everyAndroidVersionSaysFindBharosaInTheListAndNeverASwitchAtTheTop() {
        for (sdk in 29..36) {
            val plan = OnboardingPlan(startAt = PlanStep.ACCESSIBILITY)
            val p = phone(Perm.OVERLAY, sdk = sdk)
            val t = plan.begin(p)
            assertEquals(5, t.view.picture.size, "sdk $sdk")
            assertEquals(PlanWords.accessPicture("Bharosa"), t.view.picture, "sdk $sdk")
            assertTrue(t.view.picture[0].en.startsWith("1. Find 'Bharosa' under Downloaded apps"), "sdk $sdk")
            assertEquals("2. Tap 'Bharosa'.", t.view.picture[1].en, "sdk $sdk")
            assertEquals("3. Turn on the switch 'Use Bharosa'.", t.view.picture[2].en, "sdk $sdk")
            val go = plan.primary(p)
            val said = assertNotNull(go.cmd<PlanCmd.Say>()).words
            assertEquals(PlanWords.accessGo("Bharosa"), said, "sdk $sdk")
            val open = assertNotNull(go.cmd<PlanCmd.Open>())
            assertTrue(open.highlight, "sdk $sdk: the highlight is asked for as a bonus")
            assertFalse(open.appInfo)
            // The hint over Settings is the caption while away.
            val caption = go.view.caption
            for (line in t.view.picture + listOf(said, caption)) {
                assertFalse(line.en.contains("at the top"), "sdk $sdk: ${line.en}")
                assertFalse(line.hi.contains("सबसे ऊपर"), "sdk $sdk: ${line.hi}")
                assertFalse(line.te.contains("పైన"), "sdk $sdk: ${line.te}")
            }
            assertTrue(said.en.startsWith("On the next page, find 'Bharosa'"), said.en)
            assertTrue(caption.en.contains("find 'Bharosa'"), caption.en)
        }
    }

    @Test fun accessibilityTurnedOnMovesOnByItselfAndBringsBharosaBack() {
        val plan = OnboardingPlan(startAt = PlanStep.ACCESSIBILITY)
        plan.begin(phone()); plan.primary(phone())
        assertTrue(plan.poll(phone()).cmds.isEmpty(), "still off: nothing happens")
        val t = plan.poll(phone(Perm.ACCESSIBILITY))
        assertIs<PlanCmd.StopGuide>(t.cmds.first())
        assertNotNull(t.cmd<PlanCmd.BringBack>())
        assertEquals(StepState.GRANTED, plan.state(PlanStep.ACCESSIBILITY))
        assertEquals(PlanStep.MIC, t.view.step)
    }

    @Test fun backWithoutItOnAndroid13ShowsTheRestrictedSettingsHelpThenAppInfo() {
        val plan = OnboardingPlan(startAt = PlanStep.ACCESSIBILITY)
        val p = phone(sdk = 34)
        plan.begin(p); plan.primary(p)
        val back = plan.returned(p)
        assertEquals(Phase.RESTRICTED_HELP, plan.phase)
        assertEquals(PlanWords.RESTRICTED_HELP, back.view.caption)
        assertEquals(PlanWords.OPEN_APP_INFO, back.view.primary)
        val open = assertNotNull(plan.primary(p).cmd<PlanCmd.Open>())
        assertTrue(open.appInfo)
        assertTrue(plan.again(p).cmds.any { it is PlanCmd.Open })
    }

    @Test fun backWithoutItOnOlderAndroidSaysNotYet() {
        val plan = OnboardingPlan(startAt = PlanStep.ACCESSIBILITY)
        val p = phone(sdk = 31)
        plan.begin(p); plan.primary(p)
        val back = plan.returned(p)
        assertEquals(Phase.INTRO, plan.phase)
        assertEquals(PlanWords.NOT_YET, back.view.caption)
    }

    @Test fun withTheServiceOnEveryLaterStepArmsTheCursor() {
        val plan = OnboardingPlan(startAt = PlanStep.MIC)
        val p = phone(Perm.ACCESSIBILITY)
        plan.begin(p)
        val micTurn = plan.primary(p)
        assertNull(micTurn.cmd<PlanCmd.Say>(), "the service speaks the step beside the pointer")
        val mic = assertNotNull(micTurn.cmd<PlanCmd.Open>())
        val g = assertNotNull(mic.guide)
        assertTrue(g.pointInPermissionDialog)
        assertTrue("While using the app" in g.steps.single().labels)
        // Jump to DND: its guide points at Bharosa's row, the switch and Allow.
        val plan2 = OnboardingPlan(startAt = PlanStep.DND)
        plan2.begin(p)
        val dnd = assertNotNull(assertNotNull(plan2.primary(p).cmd<PlanCmd.Open>()).guide)
        assertEquals(3, dnd.steps.size)
        assertFalse(dnd.pointInPermissionDialog)
    }

    @Test fun withoutTheServiceLaterStepsAreSpokenOnly() {
        val plan = OnboardingPlan(startAt = PlanStep.DND)
        val p = phone() // skipped accessibility
        plan.begin(p)
        val t = plan.primary(p)
        assertNull(assertNotNull(t.cmd<PlanCmd.Open>()).guide)
        assertTrue(assertNotNull(t.cmd<PlanCmd.Say>()).words.en.contains("tap 'Bharosa'"))
    }

    @Test fun grantedStepsAndStepsNotOnThisPhoneArePassedOverSilently() {
        val plan = OnboardingPlan()
        val p = phone(Perm.ACCESSIBILITY, Perm.MIC, Perm.CALENDAR, unavailable = setOf(Perm.NOTIFICATIONS))
        plan.begin(p)
        val t = plan.languageChosen(p)
        assertEquals(PlanStep.CONTACTS, t.view.step)
        assertEquals(StepState.GRANTED, plan.state(PlanStep.MIC))
        assertEquals(StepState.UNAVAILABLE, plan.state(PlanStep.NOTIFICATIONS))
        assertEquals(1, t.cmds.filterIsInstance<PlanCmd.Say>().size, "only the step it stops at is spoken")
        // Back skips the granted and unavailable ones too.
        assertEquals(PlanStep.LANGUAGE, plan.back(p).view.step)
    }

    @Test fun backReturnsToASkippedStep() {
        val plan = OnboardingPlan(startAt = PlanStep.CONTACTS)
        val p = phone(Perm.ACCESSIBILITY, Perm.MIC, Perm.NOTIFICATIONS, Perm.CALENDAR)
        plan.begin(p)
        assertEquals(PlanStep.DND, plan.skip(p).view.step)
        val t = plan.back(p)
        assertEquals(PlanStep.CONTACTS, t.view.step)
        assertEquals(StepState.WAITING, plan.state(PlanStep.CONTACTS))
    }

    @Test fun skipFromSettingsBringsBharosaBackAndTheSummaryShowsItOff() {
        val plan = OnboardingPlan(startAt = PlanStep.BATTERY)
        val p = phone(Perm.ACCESSIBILITY, Perm.MIC, Perm.DND)
        plan.begin(p); plan.primary(p)
        val t = plan.skip(p)
        assertNotNull(t.cmd<PlanCmd.BringBack>())
        assertEquals(StepState.SKIPPED, plan.state(PlanStep.BATTERY))
        assertEquals(PlanStep.DOWNLOADS, t.view.step)
        val rows = plan.summary(p)
        assertFalse(rows.single { it.step == PlanStep.BATTERY }.on)
        assertTrue(rows.single { it.step == PlanStep.MIC }.on)
        assertEquals(listOf(PlanStep.WRITE_SETTINGS), plan.missingNeeded(p))
    }

    @Test fun downloadsThenTrustedPeoplePlaceholderThenSummary() {
        val all = Perm.entries.toTypedArray()
        val plan = OnboardingPlan(startAt = PlanStep.DOWNLOADS)
        val p = phone(*all)
        val t0 = plan.begin(p)
        assertEquals(PlanWords.DOWNLOAD_ALL, t0.view.primary)
        assertNotNull(plan.primary(p).cmd<PlanCmd.StartDownloads>())
        assertEquals(PlanWords.NEXT, plan.view(p).primary)
        val t1 = plan.downloadsSettled(p)
        assertEquals(PlanStep.TRUSTED_PEOPLE, t1.view.step)
        assertTrue(t1.view.showSkip)
        val t2 = plan.primary(p)
        assertEquals(PlanStep.SUMMARY, t2.view.step)
        assertTrue(t2.view.summary.all { it.on })
        assertTrue(assertNotNull(t2.cmd<PlanCmd.Say>()).words.en.startsWith("Everything Bharosa needs is on"))
        assertFalse(t2.view.showSkip)
        assertNotNull(plan.primary(p).cmd<PlanCmd.Finish>())
    }

    @Test fun summarySaysWhatNeededIsStillOffInEveryLanguage() {
        val plan = OnboardingPlan(startAt = PlanStep.SUMMARY)
        val t = plan.begin(phone(Perm.ACCESSIBILITY))
        val say = assertNotNull(t.cmd<PlanCmd.Say>()).words
        assertTrue(say.en.contains("Microphone") && say.en.contains("Do Not Disturb access"))
        assertTrue(say.hi.contains("माइक्रोफ़ोन")); assertTrue(say.te.contains("మైక్రోఫోన్"))
        assertTrue(t.view.summary.size == Perm.entries.size)
    }

    @Test fun pressingAllowWhenAlreadyGrantedJustMovesOn() {
        val plan = OnboardingPlan(startAt = PlanStep.MIC)
        plan.begin(phone(Perm.ACCESSIBILITY))
        val t = plan.primary(phone(Perm.ACCESSIBILITY, Perm.MIC))
        assertEquals(PlanStep.NOTIFICATIONS, t.view.step)
        assertTrue(t.cmds.none { it is PlanCmd.BringBack }, "never left Bharosa")
    }

    @Test fun dialogDeniedComesBackToTheStepWithAgainAndSkip() {
        val plan = OnboardingPlan(startAt = PlanStep.CALENDAR)
        val p = phone(Perm.ACCESSIBILITY)
        plan.begin(p); plan.primary(p)
        val t = plan.returned(p)
        assertEquals(Phase.INTRO, plan.phase)
        assertTrue(t.view.showAgain && t.view.showSkip)
        assertEquals(PlanWords.ALLOW, t.view.primary)
    }

    @Test fun dialogStepsReadAsOneSentenceInEnglish() {
        // Design QA, 20 Dec: the calendar step read "Android will ask; Tap 'Allow'." (a capital after a semicolon).
        assertEquals("Tap Allow below. When Android asks, tap 'Allow'.", PlanWords.instruction(PlanStep.CALENDAR, false, "Bharosa").en)
        assertEquals("Tap Allow below. When Android asks, tap 'While using the app'.", PlanWords.instruction(PlanStep.MIC, false, "Bharosa").en)
    }

    @Test fun everyStepHasWordsInAllThreeLanguages() {
        for (s in PlanStep.entries) {
            for (tri in listOf(PlanWords.title(s), PlanWords.why(s), PlanWords.intro(s, true, "Bharosa"), PlanWords.instruction(s, false, "Bharosa"))) {
                assertTrue(tri.en.isNotBlank() && tri.hi.isNotBlank() && tri.te.isNotBlank(), "$s: $tri")
                assertTrue(tri.hi.any { it in '\u0900'..'\u097F' }, "$s Hindi in Devanagari: ${tri.hi}")
                assertTrue(tri.te.any { it in '\u0C00'..'\u0C7F' }, "$s Telugu in Telugu script: ${tri.te}")
            }
        }
    }
}
