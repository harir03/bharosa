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

    @Test fun everyProblemHasWordsInAllThreeLanguagesNamingTheLanguage() {
        for (p in VoiceProblem.entries) {
            val w = VoiceHelp.words(p, "తెలుగు")
            assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank(), p.name)
        }
        assertTrue(VoiceHelp.words(VoiceProblem.LANGUAGE_MISSING, "తెలుగు").en.contains("తెలుగు"))
        assertTrue(VoiceHelp.words(VoiceProblem.NO_VOICE_FOR_LANGUAGE, "हिंदी").te.contains("हिंदी"))
    }

    @Test fun checkLineSaysWhatWillWork() {
        assertEquals("Voice check (te-IN): speech in NONE (type or tap); speech out yes, but NO te-IN voice (captions only)",
            VoiceHelp.checkLine(recognizer = false, onDevice = false, tts = true, voiceForLanguage = false, langTag = "te-IN"))
        assertEquals("Voice check (en-IN): speech in yes, on-device recognizer; speech out yes",
            VoiceHelp.checkLine(true, true, true, true, "en-IN"))
        assertTrue(VoiceHelp.checkLine(true, false, null, null, "hi-IN").endsWith("speech out starting"))
        assertTrue(VoiceHelp.checkLine(true, false, false, null, "hi-IN").endsWith("NONE (captions only)"))
    }

    @Test fun startLanguageIsTheSavedChoiceElseEnglish() {
        assertEquals("en", VoiceHelp.startTag("en", "te"))
        assertEquals("te", VoiceHelp.startTag("te-IN", "en"))
        assertEquals("hi", VoiceHelp.startTag("hi", "te"))
        // A fresh install (nothing saved) starts in English, whatever the phone's language.
        assertEquals("en", VoiceHelp.startTag(null, "hi"))
        assertEquals("en", VoiceHelp.startTag(null, "te"))
        assertEquals("en", VoiceHelp.startTag(null, "en"))
        assertEquals("en", VoiceHelp.startTag(null, "fr"))
        assertEquals("en", VoiceHelp.startTag("xx", "fr"))
        assertEquals("en", VoiceHelp.DEFAULT_TAG)
    }
}
