package app.bharosa.core.voice

import app.bharosa.core.flow.Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VoiceChoiceTest {
    private fun v(name: String, tag: String, net: Boolean = false, q: Int = 300, notInstalled: Boolean = false, f: Set<String> = emptySet()) =
        TtsVoice(name, tag, net, notInstalled, q, f)

    private val phone = listOf(
        v("te-in-x-tem-network", "te-IN", net = true, q = 400),
        v("te-in-x-tem-local", "te-IN", q = 400),
        v("te-in-x-tef-local", "te-IN", q = 400),
        v("te-in-x-teg-local", "te-IN", notInstalled = true),
        v("te-in-x-teh-network", "te-IN", net = true),
        v("hi-in-x-hia-local", "hi-IN"),
        v("en-us-x-sfg-local", "en-US", q = 500),
        v("en-in-x-ena-local", "en-IN"),
        v("en-in-x-enc-network", "en-IN", net = true),
        v("en_IN_female_2", "en_IN", f = setOf("networkTimeoutMs")),
    )

    @Test fun onlyTheChosenLanguageOfflineFirstAndNoMissingData() {
        val te = VoiceChoice.options(phone, "te-IN")
        assertEquals(listOf("te-in-x-tef-local", "te-in-x-tem-local", "te-in-x-teh-network"), te.map { it.name })
        assertEquals(listOf(1, 2, 3), te.map { it.number })
        assertEquals(listOf(false, false, true), te.map { it.needsInternet })
    }

    @Test fun theSameVoiceOfflineAndOnlineIsShownOnceAsOffline() {
        val te = VoiceChoice.options(phone, "te-IN")
        assertTrue(te.none { it.name == "te-in-x-tem-network" })
    }

    @Test fun indiaBeforeOtherCountriesEvenOverQuality() {
        val en = VoiceChoice.options(phone, "en-IN")
        assertEquals(listOf("en-in-x-ena-local", "en_IN_female_2", "en-us-x-sfg-local", "en-in-x-enc-network"), en.map { it.name })
        assertEquals(listOf(false, false, true, false), en.map { it.otherAccent })
    }

    @Test fun languageAloneFallsBackToAnyCountry() {
        val en = VoiceChoice.options(phone, "en")
        assertTrue(en.none { it.otherAccent })
        assertEquals(4, en.size)
    }

    @Test fun noneForALanguageWithNoVoice() {
        assertTrue(VoiceChoice.options(phone.filter { !it.localeTag.startsWith("hi") }, "hi-IN").isEmpty())
        assertTrue(VoiceChoice.options(emptyList(), "te-IN").isEmpty())
        assertTrue(VoiceChoice.options(listOf(v("te-x", "te-IN", f = setOf(VoiceChoice.FEATURE_NOT_INSTALLED))), "te-IN").isEmpty())
    }

    @Test fun atMostSix() {
        val many = (1..10).map { v("hi-$it", "hi-IN") }
        assertEquals(VoiceChoice.MAX, VoiceChoice.options(many, "hi-IN").size)
    }

    @Test fun genderOnlyWhenTheVoiceSaysSo() {
        assertEquals(VoiceGender.FEMALE, VoiceChoice.gender(v("en_IN_female_2", "en-IN")))
        assertEquals(VoiceGender.MALE, VoiceChoice.gender(v("hi-in-male-1", "hi-IN")))
        assertEquals(VoiceGender.FEMALE, VoiceChoice.gender(v("x", "hi-IN", f = setOf("gender=female"))))
        // No guessing from letters inside a code ("tef", "tem") or from "Lakshmi"-like names.
        assertNull(VoiceChoice.gender(v("te-in-x-tef-local", "te-IN")))
        assertNull(VoiceChoice.gender(v("te-in-x-tem-local", "te-IN")))
        assertNull(VoiceChoice.gender(v("Lakshmi", "te-IN")))
        assertNull(VoiceChoice.gender(v("Manish", "hi-IN")))
        assertNull(VoiceChoice.gender(v("female-male-mix", "hi-IN")))
    }

    @Test fun notesArePlainAndOnlyWhenThereIsSomethingToSay() {
        val en = VoiceChoice.options(phone, "en-IN").associateBy { it.name }
        assertNull(en.getValue("en-in-x-ena-local").note)
        assertEquals("Woman's voice", en.getValue("en_IN_female_2").note?.en)
        assertEquals("Other accent", en.getValue("en-us-x-sfg-local").note?.en)
        assertEquals("Needs internet", en.getValue("en-in-x-enc-network").note?.en)
        assertEquals("Voice 2", en.getValue("en_IN_female_2").label.en)
        assertEquals("గొంతు 2", en.getValue("en_IN_female_2").label.te)
        assertEquals("आवाज़ 2", en.getValue("en_IN_female_2").label.hi)
        val both = VoiceOption("x", 1, VoiceGender.MALE, needsInternet = true, otherAccent = false).note!!
        assertEquals("Man's voice · Needs internet", both.en)
        assertTrue(both.te.contains("·") && both.hi.contains("·"))
    }

    @Test fun paceSteps() {
        assertEquals(listOf(0.85f, 1.0f, 1.15f), SpeechPace.entries.map { it.rate })
        assertEquals(SpeechPace.NORMAL, SpeechPace.ofName(null))
        assertEquals(SpeechPace.NORMAL, SpeechPace.ofName("LOUD"))
        assertEquals(SpeechPace.FASTER, SpeechPace.ofName("FASTER"))
        assertEquals("Slower", SpeechPace.SLOWER.words.en)
    }

    @Test fun savedChoiceRoundTrips() {
        val s = VoiceSaved().withVoice("te-IN", "te-in-x-tef-local").withVoice("hi", "odd;na=me%1").withPace(SpeechPace.SLOWER)
        val back = VoiceSaved.decode(s.encode())
        assertEquals(s, back)
        assertEquals("te-in-x-tef-local", back.voiceFor("te-IN"))
        assertEquals("odd;na=me%1", back.voiceFor("hi-IN"))
        assertNull(back.voiceFor("en-IN"))
        assertEquals(SpeechPace.SLOWER, back.pace)
        assertTrue(s.encode().startsWith("v1;pace=SLOWER"))
    }

    @Test fun clearingAVoiceGoesBackToTheUsualOne() {
        val s = VoiceSaved().withVoice("te-IN", "a").withVoice("te-IN", null)
        assertNull(s.voiceFor("te-IN"))
        assertEquals(VoiceSaved(), VoiceSaved.decode(s.encode()))
    }

    @Test fun badSavedLinesGiveTheDefaults() {
        for (bad in listOf(null, "", "garbage", "v2;pace=FASTER", "v1;pace", "v1;=x", "v1;te=%Z1", "v1;te=%4")) {
            val d = VoiceSaved.decode(bad)
            assertNull(d.voiceFor("te-IN"), "$bad")
        }
        assertEquals(SpeechPace.NORMAL, VoiceSaved.decode("v1;pace=WHAT").pace)
        assertEquals(SpeechPace.FASTER, VoiceSaved.decode("v1;pace=FASTER;te=%4").pace)
    }

    @Test fun aVoiceRemovedSinceIsNotAskedFor() {
        val s = VoiceSaved().withVoice("te-IN", "te-in-x-tef-local")
        assertEquals("te-in-x-tef-local", VoiceChoice.usable(s, phone, "te-IN"))
        assertNull(VoiceChoice.usable(s, phone.filter { it.name != "te-in-x-tef-local" }, "te-IN"))
        assertNull(VoiceChoice.usable(s.withVoice("te-IN", "te-in-x-teg-local"), phone, "te-IN"))
        // A Telugu voice is never used for Hindi.
        assertNull(VoiceChoice.usable(VoiceSaved(mapOf("hi" to "te-in-x-tef-local")), phone, "hi-IN"))
    }

    @Test fun everyLineHasThreeLanguages() {
        val words = VoiceWords::class.java.declaredFields.filter { it.type == Words::class.java }
            .onEach { it.isAccessible = true }.associate { it.name to it.get(VoiceWords) as Words }
        assertTrue(words.size >= 20, "found ${words.size}")
        for ((name, w) in words) {
            assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank(), name)
            assertTrue(w.hi.any { it in '\u0900'..'\u097F' }, "$name hi")
            assertTrue(w.te.any { it in '\u0C00'..'\u0C7F' }, "$name te")
            for (m in listOf("%s", "%d")) assertTrue((m in w.en) == (m in w.hi) && (m in w.en) == (m in w.te), "$name $m")
        }
    }

    @Test fun noVoiceLineNamesTheLanguageInEachScript() {
        val te = VoiceWords.noneInstalled("te-IN")
        assertTrue(te.en.startsWith("No Telugu voice"))
        assertTrue("తెలుగు" in te.te && "तेलुगु" in te.hi)
        assertTrue("Hindi" in VoiceWords.noneInstalled("hi").en)
        assertTrue("%s" !in VoiceWords.noneInstalled("xx").en)
    }

    @Test fun sampleIsShortAndNeverPromisesSafety() {
        for (l in listOf("en", "hi", "te")) assertTrue(VoiceWords.SAMPLE.get(l).length < 80)
        assertTrue(!Regex("\\bsafe\\b", RegexOption.IGNORE_CASE).containsMatchIn(VoiceWords.SAMPLE.en))
    }
}
