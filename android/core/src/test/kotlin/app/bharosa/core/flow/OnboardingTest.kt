package app.bharosa.core.flow

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

class OnboardingTest {

    @Test fun eightStepsInTheOrderThePersonMeetsThem() {
        assertEquals(
            listOf("LANGUAGE", "MIC", "CALENDAR", "DND", "WRITE_SETTINGS", "ACCESSIBILITY", "LANGUAGES", "START"),
            Onboarding.STEPS.map { it.name },
        )
        assertEquals(8, Onboarding.TOTAL)
        assertEquals("Step 2 of 8", Onboarding.stepOf(OnboardStep.MIC).en)
        assertEquals("Step 8 of 8", Onboarding.stepOf(OnboardStep.START).en)
        assertTrue(Onboarding.stepOf(OnboardStep.MIC).te.contains("2 / 8"))
        assertEquals(
            listOf(OnboardStep.MIC, OnboardStep.CALENDAR, OnboardStep.DND, OnboardStep.WRITE_SETTINGS, OnboardStep.ACCESSIBILITY),
            Onboarding.PERMISSIONS,
        )
    }

    @Test fun nextAndBackStopAtTheEnds() {
        assertEquals(OnboardStep.MIC, Onboarding.next(OnboardStep.LANGUAGE))
        assertEquals(OnboardStep.START, Onboarding.next(OnboardStep.LANGUAGES))
        assertEquals(OnboardStep.START, Onboarding.next(OnboardStep.START))
        assertEquals(OnboardStep.LANGUAGE, Onboarding.back(OnboardStep.LANGUAGE))
        assertEquals(OnboardStep.ACCESSIBILITY, Onboarding.back(OnboardStep.LANGUAGES))
        assertFalse(Onboarding.showBack(OnboardStep.LANGUAGE))
        assertTrue(Onboarding.showBack(OnboardStep.START))
    }

    @Test fun firstTimeStartsAtTheLanguageReopenedAtTheFirstMissingPermission() {
        assertEquals(OnboardStep.LANGUAGE, Onboarding.start(reopened = false) { true })
        val have = setOf(OnboardStep.MIC, OnboardStep.CALENDAR)
        assertEquals(OnboardStep.DND, Onboarding.start(reopened = true) { it in have })
        assertEquals(OnboardStep.LANGUAGES, Onboarding.start(reopened = true) { true })
    }

    @Test fun movesOnByItselfOnlyAfterThePersonPressedAndItIsGranted() {
        assertTrue(Onboarding.advanceOnReturn(OnboardStep.DND, pressed = true, granted = true))
        assertFalse(Onboarding.advanceOnReturn(OnboardStep.DND, pressed = true, granted = false), "came back without allowing")
        assertFalse(Onboarding.advanceOnReturn(OnboardStep.MIC, pressed = false, granted = true), "opened already allowed: wait for Next")
        assertFalse(Onboarding.advanceOnReturn(OnboardStep.LANGUAGES, pressed = true, granted = true), "downloads never jump on")
        assertFalse(Onboarding.advanceOnReturn(OnboardStep.START, pressed = true, granted = true))
    }

    @Test fun oneWhiteButtonPerStepAndItsWords() {
        assertEquals(Primary.NONE, Onboarding.primary(OnboardStep.LANGUAGE, granted = false))
        assertEquals(Primary.ALLOW, Onboarding.primary(OnboardStep.MIC, granted = false))
        assertEquals(Primary.ALLOW, Onboarding.primary(OnboardStep.CALENDAR, granted = false))
        assertEquals(Primary.NEXT, Onboarding.primary(OnboardStep.MIC, granted = true))
        for (s in listOf(OnboardStep.DND, OnboardStep.WRITE_SETTINGS, OnboardStep.ACCESSIBILITY)) {
            assertEquals(Primary.OPEN_SETTING, Onboarding.primary(s, granted = false))
            assertEquals(Primary.NEXT, Onboarding.primary(s, granted = true))
        }
        assertEquals(Primary.DOWNLOAD, Onboarding.primary(OnboardStep.LANGUAGES, granted = false, missing = true))
        assertEquals(Primary.NEXT, Onboarding.primary(OnboardStep.LANGUAGES, granted = false, missing = false))
        assertEquals(Primary.START, Onboarding.primary(OnboardStep.START, granted = false))
        for (p in Primary.entries.filter { it != Primary.NONE }) {
            val w = Onboarding.label(p)
            assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank(), "$p needs all three languages")
        }
        assertEquals("Open the setting", Onboarding.label(Primary.OPEN_SETTING).en)
    }

    @Test fun skipOnlyWhileThereIsSomethingToSkip() {
        assertFalse(Onboarding.showSkip(OnboardStep.LANGUAGE, granted = false))
        assertFalse(Onboarding.showSkip(OnboardStep.START, granted = false))
        assertTrue(Onboarding.showSkip(OnboardStep.MIC, granted = false))
        assertFalse(Onboarding.showSkip(OnboardStep.MIC, granted = true))
        assertTrue(Onboarding.showSkip(OnboardStep.LANGUAGES, granted = false, missing = true))
        assertFalse(Onboarding.showSkip(OnboardStep.LANGUAGES, granted = false, missing = false))
        // Skip goes on to the next step and remembers nothing as refused: reopened, the step is offered again.
        assertEquals(OnboardStep.CALENDAR, Onboarding.next(OnboardStep.MIC))
        assertEquals(OnboardStep.MIC, Onboarding.start(reopened = true) { it != OnboardStep.MIC })
    }

    @Test fun startScreenNamesOnlyTheNeededPermissionsStillMissing() {
        val optional = Onboarding.PERMISSIONS.filter { it.optional }
        assertEquals(listOf(OnboardStep.CALENDAR, OnboardStep.ACCESSIBILITY), optional)
        assertEquals(emptyList(), Onboarding.missingNeeded { it.optional.not() })
        assertEquals(listOf(OnboardStep.MIC), Onboarding.missingNeeded { it != OnboardStep.MIC })
        assertEquals(listOf(OnboardStep.MIC, OnboardStep.DND, OnboardStep.WRITE_SETTINGS), Onboarding.missingNeeded { false })
    }

    @Test fun languagesStepPromisesNoDownloadByBharosaItself() {
        assertTrue(Onboarding.LANGUAGES_WHY.en.contains("downloads nothing itself"))
        assertFalse(Onboarding.LANGUAGES_WHY.en.contains("nothing leaves the phone"))
    }

    /** The screen code keeps the contract MainActivity relies on and the elder-first sizes. */
    @Test fun firstRunKeepsItsContract() {
        val root = listOf(File("../app/src/main/java/app/bharosa"), File("app/src/main/java/app/bharosa"))
            .firstOrNull { it.isDirectory } ?: fail("app sources not found from ${File(".").absolutePath}")
        val first = File(root, "ui/FirstRun.kt").readText()
        for (s in listOf("const val PREFS", "const val KEY_DONE", "const val REQ_MIC", "const val REQ_CALENDAR",
            "fun done(", "fun markDone(", "fun hasMic(", "fun refresh()", "fun view()", "Onboarding.")) {
            assertTrue(first.contains(s), "FirstRun lost $s")
        }
        assertFalse(first.contains("R.string"), "people-facing strings come from Words, not R.string")
        val card = File(root, "ui/LanguageCard.kt").readText()
        assertTrue(card.contains("triggerModelDownload") && card.contains("checkRecognitionSupport"))
        assertTrue(card.contains("destroy()"), "recognizers made for the checks are destroyed")
        assertTrue(card.contains("ACTION_INSTALL_TTS_DATA"))
    }
}
