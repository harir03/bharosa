package app.bharosa.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledVoicesTest {
    @Test fun idsAreUnique() {
        val ids = BundledVoices.all().map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        val labels = BundledVoices.all().map { it.label }
        assertEquals(labels.size, labels.toSet().size)
    }

    @Test fun everyLanguageHasAVoice() {
        for (lang in listOf("en", "hi", "te")) assertTrue(lang, BundledVoices.forLang(lang).isNotEmpty())
        assertTrue(BundledVoices.all().all { it.lang in setOf("en", "hi", "te") })
    }

    @Test fun englishFirst() {
        assertEquals("en", BundledVoices.all().first().lang)
    }

    @Test fun everyVoiceHasAModel() {
        for (v in BundledVoices.all()) assertNotNull(v.id, BundledVoices.model(v.id))
        // Telugu reads through the Hindi models in Devanagari letters.
        for (v in BundledVoices.forLang("te")) assertTrue(BundledVoices.model(v.id)!!.teluguToDevanagari)
        for (v in BundledVoices.forLang("en") + BundledVoices.forLang("hi")) assertFalse(BundledVoices.model(v.id)!!.teluguToDevanagari)
    }

    @Test fun labelsArePlainEnglish() {
        for (v in BundledVoices.all()) assertTrue(v.label, v.label.matches(Regex("[A-Za-z0-9 ]+")))
    }

    @Test fun eachLanguageOffersBothGenders() {
        for (lang in listOf("en", "hi", "te")) {
            assertEquals(setOf(true, false), BundledVoices.forLang(lang).map { it.female }.toSet())
        }
    }
}
