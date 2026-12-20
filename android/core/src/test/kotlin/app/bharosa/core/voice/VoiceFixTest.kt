package app.bharosa.core.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Hari, 20 Dec: "the app still does not pick the voice, it asks me to install English".
 * Any English voice counts, the chosen voice is tried first, packed voices come first,
 * and "Get voice" only shows when nothing at all can speak the language.
 */
class VoiceFixTest {
    private val NOT_SUPPORTED = -2
    private val MISSING_DATA = -1

    private fun v(name: String, tag: String, net: Boolean = false, notInstalled: Boolean = false, q: Int = 300) =
        TtsVoice(name, tag, net, notInstalled, q)

    private val usOnly = listOf(v("en-us-x-sfg-local", "en-US"), v("en-gb-x-rjs-local", "en-GB"))
    private val packed = listOf(PackedVoice("bundled_en", "en", true), PackedVoice("bundled_hi", "hi", true), PackedVoice("bundled_te", "te", false))

    // ---- any English voice counts ---------------------------------------------------------------

    @Test fun anEnUsVoiceCountsForEnglishIndia() {
        assertTrue(VoiceChoice.phoneHas(usOnly, "en-IN", localeCode = MISSING_DATA, languageCode = NOT_SUPPORTED))
    }

    @Test fun engineSpellingsOfEnglishCount() {
        assertTrue(VoiceChoice.phoneHas(listOf(v("x", "en_US")), "en-IN"))
        assertTrue(VoiceChoice.phoneHas(listOf(v("y", "eng-x-lvariant-f00")), "en-IN"))
        assertTrue(VoiceChoice.phoneHas(listOf(v("z", "en")), "en-IN"))
    }

    @Test fun theEngineSayingYesToTheLanguageAloneCounts() {
        assertTrue(VoiceChoice.phoneHas(emptyList(), "en-IN", localeCode = MISSING_DATA, languageCode = 0))
        assertTrue(VoiceChoice.phoneHas(emptyList(), "en-IN", localeCode = 1, languageCode = null))
    }

    @Test fun voicesNotInstalledOrOfAnotherLanguageDoNotCount() {
        val list = listOf(v("a", "en-IN", notInstalled = true), v("b", "hi-IN"),
            TtsVoice("c", "en-US", false, features = setOf(VoiceChoice.FEATURE_NOT_INSTALLED)))
        assertFalse(VoiceChoice.phoneHas(list, "en-IN", MISSING_DATA, NOT_SUPPORTED))
    }

    @Test fun aNetworkVoiceStillCounts() {
        assertTrue(VoiceChoice.phoneHas(listOf(v("en-in-x-net", "en-IN", net = true)), "en-IN"))
    }

    // ---- the phone's steps ---------------------------------------------------------------------

    @Test fun chosenVoiceIsTriedFirstEvenWhenTheLocaleIsMissing() {
        val saved = VoiceSaved().withVoice("en-IN", "en-gb-x-rjs-local")
        val steps = VoiceChoice.phoneSteps(saved, usOnly, "en-IN")
        assertEquals(PhoneStep.UseVoice("en-gb-x-rjs-local"), steps.first())
        assertEquals(listOf(PhoneStep.UseLanguage("en-IN"), PhoneStep.UseLanguage("en")), steps.filterIsInstance<PhoneStep.UseLanguage>())
    }

    @Test fun withNothingChosenTheLocaleThenTheLanguageThenTheBestInstalledVoice() {
        val steps = VoiceChoice.phoneSteps(VoiceSaved(), usOnly, "en-IN")
        assertEquals(PhoneStep.UseLanguage("en-IN"), steps[0])
        assertEquals(PhoneStep.UseLanguage("en"), steps[1])
        assertTrue(steps[2] is PhoneStep.UseVoice, "an installed English voice is the last resort")
        assertEquals(3, steps.size)
    }

    @Test fun aChosenVoiceRemovedSinceIsNotTried() {
        val saved = VoiceSaved().withVoice("en-IN", "gone-voice")
        assertTrue(VoiceChoice.phoneSteps(saved, usOnly, "en-IN").none { it == PhoneStep.UseVoice("gone-voice") })
    }

    @Test fun theBestVoiceIsNotListedTwice() {
        val saved = VoiceSaved().withVoice("en-IN", "en-us-x-sfg-local")
        val steps = VoiceChoice.phoneSteps(saved, usOnly, "en-IN")
        assertEquals(1, steps.count { it is PhoneStep.UseVoice && it.name == "en-us-x-sfg-local" })
    }

    @Test fun noVoicesStillTriesTheLanguage() {
        assertEquals(listOf<PhoneStep>(PhoneStep.UseLanguage("te-IN"), PhoneStep.UseLanguage("te")),
            VoiceChoice.phoneSteps(VoiceSaved(), emptyList(), "te-IN"))
    }

    @Test fun phoneUsualIsNeverTriedAsAVoice() {
        val saved = VoiceSaved().withVoice("en-IN", VoiceChoice.PHONE_USUAL)
        assertTrue(VoiceChoice.phoneSteps(saved, usOnly, "en-IN").none { it == PhoneStep.UseVoice(VoiceChoice.PHONE_USUAL) })
    }

    // ---- packed voices first ---------------------------------------------------------------------

    @Test fun nothingChosenUsesThePackedVoiceForTheLanguage() {
        assertEquals(SpeakRoute.Packed("bundled_hi"), VoiceChoice.route(VoiceSaved(), "hi-IN", packed) { true })
    }

    @Test fun aPackedVoiceThatCannotPlayFallsBackToThePhone() {
        assertEquals(SpeakRoute.Phone, VoiceChoice.route(VoiceSaved(), "en-IN", packed) { false })
        val chosen = VoiceSaved().withVoice("en-IN", "bundled_en")
        assertEquals(SpeakRoute.Phone, VoiceChoice.route(chosen, "en-IN", packed) { false })
    }

    @Test fun aWorksCheckThatThrowsCountsAsNo() {
        assertEquals(SpeakRoute.Phone, VoiceChoice.route(VoiceSaved(), "en-IN", packed) { throw IllegalStateException() })
    }

    @Test fun aChosenPhoneVoiceWinsOverThePackedDefault() {
        val saved = VoiceSaved().withVoice("en-IN", "en-us-x-sfg-local")
        assertEquals(SpeakRoute.Phone, VoiceChoice.route(saved, "en-IN", packed) { true })
        assertEquals(SpeakRoute.Phone, VoiceChoice.route(VoiceSaved().withVoice("en-IN", VoiceChoice.PHONE_USUAL), "en-IN", packed) { true })
    }

    @Test fun theChosenPackedVoiceIsUsed() {
        val two = packed + PackedVoice("bundled_en_m", "en", false)
        val saved = VoiceSaved().withVoice("en-IN", "bundled_en_m")
        assertEquals(SpeakRoute.Packed("bundled_en_m"), VoiceChoice.route(saved, "en-IN", two) { true })
    }

    @Test fun anotherLanguagesPackedVoiceIsNeverUsed() {
        assertEquals(SpeakRoute.Phone, VoiceChoice.route(VoiceSaved(), "en-IN", packed.filter { it.langTag != "en" }) { true })
    }

    @Test fun pickerListsPackedVoicesFirstThenThePhones() {
        val (opts, chosen) = VoiceChoice.picker(VoiceSaved(), usOnly, "en-IN", packed) { true }
        assertTrue(opts.first().bundled)
        assertEquals("bundled_en", opts.first().name)
        assertEquals(VoiceWords.BHAROSA_VOICE, opts.first().label)
        assertEquals(listOf(false, false), opts.drop(1).map { it.bundled })
        assertEquals("Voice 1", opts[1].label.en)
        assertEquals("bundled_en", chosen, "the packed voice shows as the one in use")
    }

    @Test fun pickerWithoutAWorkingPackedVoiceShowsThePhonesAndItsChoice() {
        val saved = VoiceSaved().withVoice("en-IN", "en-gb-x-rjs-local")
        val (opts, chosen) = VoiceChoice.picker(saved, usOnly, "en-IN", packed) { false }
        assertTrue(opts.none { it.bundled })
        assertEquals("en-gb-x-rjs-local", chosen)
    }

    @Test fun twoPackedVoicesAreNumbered() {
        val two = packed + PackedVoice("bundled_en_m", "en", false)
        val opts = VoiceChoice.packedOptions(two, "en-IN") { true }
        assertEquals(listOf("Bharosa voice 1 · works offline", "Bharosa voice 2 · works offline"), opts.map { it.label.en })
        assertEquals(VoiceGender.MALE, opts[1].gender)
    }

    // ---- "Get voice" only when nothing exists ---------------------------------------------------

    @Test fun noInstallPromptWhenAPackedOrPhoneVoiceExists() {
        assertTrue(VoiceChoice.picker(VoiceSaved(), emptyList(), "te-IN", packed) { true }.first.isNotEmpty())
        assertTrue(VoiceChoice.picker(VoiceSaved(), usOnly, "en-IN", packed) { false }.first.isNotEmpty())
    }

    @Test fun installPromptOnlyWhenTrulyNothing() {
        assertTrue(VoiceChoice.picker(VoiceSaved(), usOnly, "te-IN", packed) { false }.first.isEmpty())
        assertFalse(VoiceChoice.phoneHas(usOnly, "te-IN", MISSING_DATA, NOT_SUPPORTED))
    }

    @Test fun phoneUsualReadsAsTheUsualVoice() {
        assertEquals(VoiceWords.USUAL, VoiceChoice.summary(emptyList(), VoiceChoice.PHONE_USUAL))
        assertNull(VoiceChoice.usable(VoiceSaved().withVoice("en-IN", VoiceChoice.PHONE_USUAL), usOnly, "en-IN"))
    }

    @Test fun phoneUsualSurvivesSaving() {
        val s = VoiceSaved().withVoice("en-IN", VoiceChoice.PHONE_USUAL)
        assertEquals(VoiceChoice.PHONE_USUAL, VoiceSaved.decode(s.encode()).voiceFor("en"))
    }

    @Test fun bharosaVoiceWordsInAllThree() {
        val w = VoiceWords.BHAROSA_VOICE
        assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank())
        assertTrue(VoiceWords.bharosaVoice(2).te.contains("2"))
    }
}
