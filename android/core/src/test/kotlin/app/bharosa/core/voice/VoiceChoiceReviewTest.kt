package app.bharosa.core.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Review V6 (Get voice aimed at Bharosa's engine) and V9 (the Settings row before the voice page opened). */
class VoiceChoiceReviewTest {
    // ---- V6 -------------------------------------------------------------------------------------

    @Test fun getVoiceOpensTheEngineBharosaSpeaksWith() {
        val asked = mutableListOf<String?>()
        val g = VoiceChoice.getVoice("com.google.android.tts") { asked += it; true }
        assertEquals(GetVoice("com.google.android.tts"), g)
        assertEquals(listOf<String?>("com.google.android.tts"), asked, "the other engine is never asked")
    }

    @Test fun anEngineWithoutTheInstallPageFallsBackToAnyApp() {
        assertEquals(GetVoice(null), VoiceChoice.getVoice("com.samsung.SMT") { it == null })
    }

    @Test fun anUnknownEngineAsksAnyApp() {
        assertEquals(GetVoice(null), VoiceChoice.getVoice(null) { it == null })
        assertEquals(GetVoice(null), VoiceChoice.getVoice("  ") { it == null })
    }

    @Test fun noAppWithThePageMeansNoButton() {
        assertNull(VoiceChoice.getVoice("com.google.android.tts") { false })
        assertNull(VoiceChoice.getVoice(null) { false })
    }

    // ---- V9 -------------------------------------------------------------------------------------

    private fun opt(name: String, n: Int) = VoiceOption(name, n, null, needsInternet = false, otherAccent = false)

    @Test fun noChoiceIsThePhonesUsualVoice() {
        assertEquals(VoiceWords.USUAL, VoiceChoice.summary(emptyList(), null))
        assertEquals(VoiceWords.USUAL, VoiceChoice.summary(listOf(opt("a", 1)), ""))
    }

    @Test fun aChoiceOnTheListIsNamed() {
        assertEquals("Voice 2", VoiceChoice.summary(listOf(opt("a", 1), opt("b", 2)), "b").en)
    }

    @Test fun aChoiceBeforeTheListIsReadIsStillShown() {
        // Before the voice page opened the list is empty: the row said only the speed.
        assertEquals(VoiceWords.YOUR_CHOICE, VoiceChoice.summary(emptyList(), "hi-in-x-hia-local"))
    }
}
