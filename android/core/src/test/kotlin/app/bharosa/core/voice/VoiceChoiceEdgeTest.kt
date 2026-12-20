package app.bharosa.core.voice

import app.bharosa.core.flow.Words
import java.util.Locale
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Edge cases of "Choose your voice" (tester, 20 Dec): ranking, locales, gender, the saved line, speed, languages. */
class VoiceChoiceEdgeTest {
    private fun v(name: String, tag: String, net: Boolean = false, q: Int = 300, notInstalled: Boolean = false, f: Set<String> = emptySet()) =
        TtsVoice(name, tag, net, notInstalled, q, f)

    // ---- ranking and duplicates ------------------------------------------------------------

    @Test fun networkListedFirstStillLosesToTheSameVoiceOffline() {
        val o = VoiceChoice.options(listOf(v("hi-in-x-hia-network", "hi-IN", net = true, q = 500), v("hi-in-x-hia-local", "hi-IN", q = 300)), "hi-IN")
        assertEquals(listOf("hi-in-x-hia-local"), o.map { it.name })
        assertFalse(o.single().needsInternet)
    }

    @Test fun offlineCopyNotInstalledKeepsTheOnlineCopyOnce() {
        val o = VoiceChoice.options(listOf(v("te-in-x-tef-local", "te-IN", notInstalled = true), v("te-in-x-tef-network", "te-IN", net = true)), "te-IN")
        assertEquals(listOf("te-in-x-tef-network"), o.map { it.name })
        assertTrue(o.single().needsInternet)
        assertEquals("Needs internet", o.single().note?.en)
    }

    @Test fun duplicatesDifferingOnlyInCaseOrListedTwiceShowOnce() {
        val o = VoiceChoice.options(
            listOf(v("TE-IN-X-TEF-LOCAL", "te-IN"), v("te-in-x-tef-network", "te-IN", net = true), v("te-a", "te-IN"), v("te-a", "te-IN")), "te-IN")
        assertEquals(2, o.size)
        assertEquals(listOf(1, 2), o.map { it.number })
    }

    @Test fun blankNamesAreLeftOut() {
        assertTrue(VoiceChoice.options(listOf(v("", "te-IN"), v("   ", "te-IN")), "te-IN").isEmpty())
    }

    @Test fun theOrderDoesNotDependOnHowThePhoneListsThem() {
        val all = listOf(
            v("en-in-x-ena-local", "en-IN"), v("en-in-x-enc-local", "en-IN", q = 400), v("en-us-x-sfg-local", "en-US", q = 500),
            v("en-in-x-end-network", "en-IN", net = true), v("en-gb-x-gba-local", "en-GB"), v("en-in-x-ene-local", "en-IN"),
            v("en-au-x-aua-local", "en-AU"),
        )
        val want = VoiceChoice.options(all, "en-IN").map { it.name }
        for (seed in 1..20) assertEquals(want, VoiceChoice.options(all.shuffled(java.util.Random(seed.toLong())), "en-IN").map { it.name })
        // Offline India by quality then name, then other countries, then those needing internet; six at most.
        assertEquals(listOf("en-in-x-enc-local", "en-in-x-ena-local", "en-in-x-ene-local", "en-us-x-sfg-local", "en-au-x-aua-local", "en-gb-x-gba-local"), want)
    }

    @Test fun maxZeroGivesNothingAndFewerThanMaxGivesAll() {
        val all = listOf(v("a", "hi-IN"), v("b", "hi-IN"))
        assertTrue(VoiceChoice.options(all, "hi-IN", max = 0).isEmpty())
        assertEquals(2, VoiceChoice.options(all, "hi-IN", max = 6).size)
    }

    @Test fun noVoicesAtAllAndAnUnknownLanguage() {
        assertTrue(VoiceChoice.options(emptyList(), "en-IN").isEmpty())
        assertTrue(VoiceChoice.options(listOf(v("ta-in-x-tag-local", "ta-IN")), "te-IN").isEmpty())
        assertTrue(VoiceChoice.options(listOf(v("x", "")), "te-IN").isEmpty())
        assertTrue(VoiceChoice.options(listOf(v("x", "te-IN")), "").isEmpty())
    }

    // ---- locales -----------------------------------------------------------------------

    @Test fun underscoresAndCaseInTagsAreTheSameLocale() {
        val o = VoiceChoice.options(listOf(v("a", "TE_in"), v("b", "te-IN")), "te-in")
        assertEquals(2, o.size)
        assertTrue(o.none { it.otherAccent })
    }

    @Test fun englishFallsBackToOtherCountriesMarkedAsOtherAccent() {
        val o = VoiceChoice.options(listOf(v("en-us-x-sfg-local", "en-US"), v("en-gb-x-gba-local", "en-GB")), "en-IN")
        assertEquals(2, o.size)
        assertTrue(o.all { it.otherAccent })
        assertEquals("Other accent", o.first().note?.en)
    }

    @Test fun hindiAndTeluguNeverShowAnotherLanguagesVoices() {
        val all = listOf(v("hi-in-x-hia-local", "hi-IN"), v("te-in-x-tef-local", "te-IN"), v("en-in-x-ena-local", "en-IN"), v("mr-in-x-mra-local", "mr-IN"))
        assertEquals(listOf("hi-in-x-hia-local"), VoiceChoice.options(all, "hi-IN").map { it.name })
        assertEquals(listOf("te-in-x-tef-local"), VoiceChoice.options(all, "te-IN").map { it.name })
        assertEquals(listOf("en-in-x-ena-local"), VoiceChoice.options(all, "en-IN").map { it.name })
    }

    @Test fun aVoiceForTheLanguageWithNoCountryIsNotAnotherAccent() {
        val o = VoiceChoice.options(listOf(v("te-plain", "te"), v("te-in", "te-IN")), "te-IN")
        assertEquals(listOf("te-in", "te-plain"), o.map { it.name })
        assertTrue(o.none { it.otherAccent })
    }

    /** Locale("en", "IN", "f00").toLanguageTag() is "en-IN-x-lvariant-f00": still an India voice. */
    @Test fun aVariantAfterTheCountryIsStillThatCountry() {
        val o = VoiceChoice.options(listOf(v("en-us-x-sfg-local", "en-US", q = 500), v("en_IN_f00", Locale("en", "IN", "f00").toLanguageTag())), "en-IN")
        assertEquals("en_IN_f00", o.first().name)
        assertFalse(o.first().otherAccent)
    }

    /** An engine that names locales the old three-letter way: Locale("hin", "IND").toLanguageTag() is "hin". */
    @Test fun threeLetterLanguageCodesAreTheSameLanguage() {
        val o = VoiceChoice.options(listOf(v("hin-IND", Locale("hin", "IND").toLanguageTag()), v("tel", "tel"), v("eng-IND", "eng")), "hi-IN")
        assertEquals(listOf("hin-IND"), o.map { it.name })
        assertEquals(listOf("tel"), VoiceChoice.options(listOf(v("tel", "tel")), "te-IN").map { it.name })
        assertEquals(VoiceSaved().withVoice("hi", "hin-IND").let { VoiceChoice.usable(it, listOf(v("hin-IND", "hin")), "hi-IN") }, "hin-IND")
    }

    // ---- gender ------------------------------------------------------------------------

    @Test fun genderOnlyFromWholeWords() {
        fun g(n: String, f: Set<String> = emptySet()) = VoiceChoice.gender(v(n, "en-IN", f = f))
        assertEquals(VoiceGender.FEMALE, g("en-us-x-sfg#female_1-local"))
        assertEquals(VoiceGender.MALE, g("en-us-x-sfg#male_2-local"))
        assertEquals(VoiceGender.FEMALE, g("EN_IN_FEMALE"))
        assertEquals(VoiceGender.FEMALE, g("female1"))
        assertEquals(VoiceGender.FEMALE, g("Woman voice"))
        assertEquals(VoiceGender.MALE, g("x", setOf("gender=male")))
        // Inside a word, a code or a name: no guess.
        for (n in listOf("Hermann", "human", "womanly", "maleficent", "Kamala", "SMTf00", "SMTm00", "te-in-x-tem-network", "VoiceFemale", "fem", "f", "m"))
            assertNull(g(n), n)
        // Features Google lists say nothing about gender.
        assertNull(g("en-in-x-ena-local", setOf("networkTimeoutMs", "networkRetriesCount", "embeddedTts", "legacySetLanguageVoice")))
        // Name and feature disagreeing: no guess.
        assertNull(g("female", setOf("gender=male")))
    }

    @Test fun noGenderNoteWithoutAnExplicitWord() {
        val o = VoiceChoice.options(listOf(v("te-in-x-tef-local", "te-IN"), v("te-in-x-tem-local", "te-IN")), "te-IN")
        assertTrue(o.all { it.gender == null && it.note == null })
    }

    // ---- the saved line ----------------------------------------------------------------

    @Test fun freshInstallIsEnglishTheUsualVoiceAndNormalSpeed() {
        assertEquals("en", VoiceHelp.startTag(null, "hi"))
        val s = VoiceSaved.decode(null)
        assertEquals(SpeechPace.NORMAL, s.pace)
        for (l in listOf("en-IN", "hi-IN", "te-IN")) assertNull(s.voiceFor(l))
        assertEquals("v1;pace=NORMAL", s.encode())
    }

    @Test fun badOrOtherFormatLinesNeverThrow() {
        val bad = listOf("v1", "v1;", ";;;", "v1;;;;", "v1;pace=", "v1;pace=slower", "pace=FASTER;v1", "V1;pace=FASTER", " v1;pace=FASTER",
            "v1;te", "v1;te=", "v1;te=%20", "v1;tel=x", "v1;t=x", "v1;te=%", "v1;te=%%", "v1;te=%zz", "v1;%74e=x;pace=%", "{\"te\":\"x\"}",
            "te-in-x-tef-local", "\u0000", "v1;te=\u0000")
        for (b in bad) VoiceSaved.decode(b)   // never throws
        assertEquals(SpeechPace.NORMAL, VoiceSaved.decode("v1;pace=slower").pace)   // names are as encode writes them
        assertEquals(SpeechPace.NORMAL, VoiceSaved.decode("V1;pace=FASTER").pace)
        assertNull(VoiceSaved.decode("v1;tel=x").voiceFor("te-IN"))
        assertNull(VoiceSaved.decode("v1;te=%20").voiceFor("te-IN"))
        assertEquals("x", VoiceSaved.decode("v1;%74e=x").voiceFor("te-IN"))   // an escaped key reads back
    }

    @Test fun theLastOfARepeatedKeyWins() {
        val s = VoiceSaved.decode("v1;pace=SLOWER;te=a;pace=FASTER;te=b")
        assertEquals(SpeechPace.FASTER, s.pace)
        assertEquals("b", s.voiceFor("te"))
    }

    @Test fun namesWithEveryAwkwardCharacterRoundTrip() {
        val names = listOf("a=b", "a;b", "%", "%%41", "100%", "en-us-x-sfg#female_1-local", "తెలుగు గొంతు", "हिंदी", "a b\tc", "=;%=;")
        for (n in names) {
            val s = VoiceSaved().withVoice("te-IN", n)
            assertEquals(n, VoiceSaved.decode(s.encode()).voiceFor("te-IN"), n)
        }
    }

    @Test fun keysAreTheLanguageOnly() {
        val s = VoiceSaved().withVoice("TE-in", "a").withVoice(" te_IN ", "b")
        assertEquals(mapOf("te" to "b"), s.voices)
        assertEquals("b", s.voiceFor("te"))
        assertEquals("b", s.voiceFor("TE"))
    }

    @Test fun aBlankNameClearsOnlyThatLanguage() {
        val s = VoiceSaved().withVoice("te", "a").withVoice("hi", "b").withVoice("te", "  ")
        assertNull(s.voiceFor("te"))
        assertEquals("b", s.voiceFor("hi"))
    }

    // ---- speed -------------------------------------------------------------------------

    @Test fun speedStepsAreOrderedCloseToNormalAndSurviveSaving() {
        val r = SpeechPace.entries.map { it.rate }
        assertEquals(r.sorted(), r)
        assertTrue(r.all { it in 0.7f..1.3f }, "no step so fast or slow that it sounds wrong")
        for (p in SpeechPace.entries) assertEquals(p, VoiceSaved.decode(VoiceSaved().withPace(p).encode()).pace)
        for (p in SpeechPace.entries) assertTrue(p.words.en.isNotBlank() && p.words.hi.isNotBlank() && p.words.te.isNotBlank())
        assertEquals(SpeechPace.NORMAL, VoiceSaved().pace)
    }

    @Test fun changingTheSpeedKeepsTheVoices() {
        val s = VoiceSaved().withVoice("te", "a").withPace(SpeechPace.FASTER).withPace(SpeechPace.SLOWER)
        assertEquals("a", s.voiceFor("te-IN"))
        assertEquals(SpeechPace.SLOWER, s.pace)
    }

    // ---- one choice per language -------------------------------------------------------

    private val phone = listOf(
        v("te-in-x-tef-local", "te-IN"), v("te-in-x-tem-local", "te-IN"),
        v("hi-in-x-hia-local", "hi-IN"), v("hi-in-x-hic-local", "hi-IN"),
        v("en-in-x-ena-local", "en-IN"), v("en-in-x-enc-local", "en-IN"),
    )

    @Test fun eachLanguageKeepsItsOwnChoiceWhenTheLanguageChanges() {
        var s = VoiceSaved().withVoice("te-IN", "te-in-x-tem-local")
        // Telugu -> Hindi: Hindi has no choice yet, so the usual Hindi voice; the Telugu choice stays.
        assertNull(VoiceChoice.usable(s, phone, "hi-IN"))
        s = s.withVoice("hi-IN", "hi-in-x-hic-local")
        assertEquals("hi-in-x-hic-local", VoiceChoice.usable(s, phone, "hi-IN"))
        // Back to Telugu: still the Telugu voice chosen first.
        assertEquals("te-in-x-tem-local", VoiceChoice.usable(s, phone, "te-IN"))
        assertNull(VoiceChoice.usable(s, phone, "en-IN"))
        // And it survives the saved line.
        val back = VoiceSaved.decode(s.encode())
        assertEquals("te-in-x-tem-local", VoiceChoice.usable(back, phone, "te-IN"))
        assertEquals("hi-in-x-hic-local", VoiceChoice.usable(back, phone, "hi-IN"))
    }

    @Test fun aSavedVoiceOfAnotherLanguageUnderTheWrongKeyIsNeverUsed() {
        val s = VoiceSaved(mapOf("en" to "hi-in-x-hia-local", "te" to "en-in-x-ena-local"))
        assertNull(VoiceChoice.usable(s, phone, "en-IN"))
        assertNull(VoiceChoice.usable(s, phone, "te-IN"))
    }

    @Test fun aSavedVoiceNowNeedingDataIsNotAskedFor() {
        val s = VoiceSaved().withVoice("te", "te-in-x-tef-local")
        assertNull(VoiceChoice.usable(s, listOf(v("te-in-x-tef-local", "te-IN", f = setOf(VoiceChoice.FEATURE_NOT_INSTALLED))), "te-IN"))
        assertNull(VoiceChoice.usable(s, emptyList(), "te-IN"))
    }

    @Test fun theChosenVoiceIsAlwaysAmongTheOptionsShownWhenUsable() {
        // A chosen voice that ranks seventh would be "chosen" but not on screen.
        val many = (1..8).map { v("hi-$it", "hi-IN", q = 500 - it) }
        val s = VoiceSaved().withVoice("hi", "hi-8")
        val usable = VoiceChoice.usable(s, many, "hi-IN")
        val shown = VoiceChoice.options(many, "hi-IN", chosen = usable)
        assertEquals("hi-8", usable)
        assertEquals(listOf("hi-1", "hi-2", "hi-3", "hi-4", "hi-5", "hi-8"), shown.map { it.name })
        assertEquals((1..6).toList(), shown.map { it.number })
        // Already shown, or not on the phone: the list is unchanged.
        assertEquals(VoiceChoice.options(many, "hi-IN"), VoiceChoice.options(many, "hi-IN", chosen = "hi-2"))
        assertEquals(VoiceChoice.options(many, "hi-IN"), VoiceChoice.options(many, "hi-IN", chosen = "gone"))
        assertTrue(VoiceChoice.options(many, "hi-IN", max = 0, chosen = "hi-8").isEmpty())
    }

    // ---- words -------------------------------------------------------------------------

    /** A Marathi phone (Pune) formats %d with Devanagari digits: "Voice ३" in English and Telugu. */
    @Test fun voiceNumbersAreWesternDigitsWhateverThePhoneLocale() {
        val was = Locale.getDefault()
        try {
            for (tag in listOf("mr-IN", "ar-EG", "hi-IN-u-nu-deva", "te-IN-u-nu-telu", "fa-IR")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                val w = VoiceWords.voiceN(3)
                assertEquals(Words("Voice 3", "आवाज़ 3", "గొంతు 3"), w, tag)
            }
        } finally { Locale.setDefault(was) }
    }

    @Test fun noVoiceLineForEachLanguageAndOddTags() {
        assertTrue(VoiceWords.noneInstalled("hi-IN").en.startsWith("No Hindi voice"))
        assertTrue(VoiceWords.noneInstalled("en-IN").en.startsWith("No English voice"))
        assertTrue(VoiceWords.noneInstalled("TE").en.startsWith("No Telugu voice"))
        assertTrue(VoiceWords.noneInstalled("").en.startsWith("No English voice"))
        for (l in listOf("en", "hi", "te")) assertFalse("%" in VoiceWords.noneInstalled("$l-IN").get(l))
    }

    @Ignore("Product decision for Hari: once a voice is chosen there is no button to go back to the phone's usual voice (Use this voice hides on the chosen card).")
    @Test fun canGoBackToTheUsualVoice() { }

    @Ignore("Product decision for Hari: Settings > Voice reads 'Normal' alone before the voice page is first opened when a voice was chosen (the number needs the phone's list).")
    @Test fun settingsRowNamesTheChosenVoiceBeforeThePageOpens() { }
}
