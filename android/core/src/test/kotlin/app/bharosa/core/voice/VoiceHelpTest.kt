package app.bharosa.core.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VoiceHelpTest {
    @Test fun errorCodesMapToProblemsThePersonCanActOn() {
        assertEquals(VoiceProblem.NOTHING_HEARD, VoiceHelp.fromError(6))
        assertEquals(VoiceProblem.NOTHING_HEARD, VoiceHelp.fromError(7))
        assertEquals(VoiceProblem.LANGUAGE_MISSING, VoiceHelp.fromError(12))
        assertEquals(VoiceProblem.LANGUAGE_MISSING, VoiceHelp.fromError(13))
        assertEquals(VoiceProblem.NEEDS_INTERNET, VoiceHelp.fromError(2))
        assertEquals(VoiceProblem.NEEDS_INTERNET, VoiceHelp.fromError(1))
        assertEquals(VoiceProblem.NO_AUDIO, VoiceHelp.fromError(3))
        assertEquals(VoiceProblem.MIC_REFUSED, VoiceHelp.fromError(9))
        assertEquals(VoiceProblem.BUSY, VoiceHelp.fromError(8))
        assertEquals(VoiceProblem.RECOGNIZER_FAILED, VoiceHelp.fromError(5))
        assertEquals(VoiceProblem.RECOGNIZER_FAILED, VoiceHelp.fromError(999))
    }

    @Test fun onlyNothingHeardIsLeftToTheFlow() {
        assertFalse(VoiceHelp.tellsPerson(VoiceProblem.NOTHING_HEARD))
        for (p in VoiceProblem.entries.filter { it != VoiceProblem.NOTHING_HEARD }) assertTrue(VoiceHelp.tellsPerson(p), p.name)
    }

    @Test fun everyProblemHasWordsInBothLanguagesNamingTheLanguage() {
        for (p in VoiceProblem.entries) {
            val w = VoiceHelp.words(p, "हिंदी")
            assertTrue(w.en.isNotBlank() && w.hi.isNotBlank(), p.name)
        }
        assertTrue(VoiceHelp.words(VoiceProblem.LANGUAGE_MISSING, "हिंदी").en.contains("हिंदी"))
        assertTrue(VoiceHelp.words(VoiceProblem.NO_VOICE_FOR_LANGUAGE, "हिंदी").hi.contains("हिंदी"))
    }

    @Test fun checkLineSaysWhatWillWork() {
        assertEquals("Voice check (hi-IN): speech in NONE (type or tap); speech out yes, but NO hi-IN voice (captions only)",
            VoiceHelp.checkLine(recognizer = false, onDevice = false, tts = true, voiceForLanguage = false, langTag = "hi-IN"))
        assertEquals("Voice check (en-IN): speech in yes, on-device recognizer; speech out yes",
            VoiceHelp.checkLine(true, true, true, true, "en-IN"))
        assertTrue(VoiceHelp.checkLine(true, false, null, null, "hi-IN").endsWith("speech out starting"))
        assertTrue(VoiceHelp.checkLine(true, false, false, null, "hi-IN").endsWith("NONE (captions only)"))
    }

    @Test fun startLanguageFollowsTheSavedChoiceThenThePhone() {
        assertEquals("en", VoiceHelp.startTag("en", "hi"))
        assertEquals("hi", VoiceHelp.startTag("hi", "en"))
        assertEquals("hi", VoiceHelp.startTag(null, "hi"))
        assertEquals("en", VoiceHelp.startTag(null, "en"))
        assertEquals("en", VoiceHelp.startTag(null, "fr"))
        assertEquals("en", VoiceHelp.startTag("xx", "fr"))
    }

    @Test fun anOldSavedTeluguChoiceFallsBackToTheDefault() {
        // Older installs could save "te"; Bharosa now speaks only Hindi and English.
        assertEquals("hi", VoiceHelp.startTag("te", "hi"))
        assertEquals("en", VoiceHelp.startTag("te", "en"))
        assertEquals("en", VoiceHelp.startTag("te-IN", "te"))
        assertEquals("en", VoiceHelp.startTag("", "fr"))
    }
}
