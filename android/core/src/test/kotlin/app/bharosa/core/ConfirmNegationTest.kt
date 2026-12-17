package app.bharosa.core

import app.bharosa.core.Confirm.Answer.NO
import app.bharosa.core.Confirm.Answer.UNCLEAR
import app.bharosa.core.Confirm.Answer.YES
import kotlin.test.Test
import kotlin.test.assertEquals

/** Matcher builder: a negated or deferred yes is never a yes, in all three languages. */
class ConfirmNegationTest {

    @Test fun negatedYesPhrasesAreNo() {
        for (s in listOf(
            // English
            "do not do it", "please do not do it", "not ok", "it is not okay", "never", "no never",
            "yes, but not now", "ok not yet", "nope", "nah", "never mind", "hold on", "leave it", "do it later",
            // Hindi
            "मत करो", "नहीं करो", "ठीक नहीं है", "हाँ, नही", "अभी नहीं", "बाद में करना", "रहने दो", "रुकिए",
            "theek nahin hai", "haan nahi", "nahin karo", "abhi nahi", "baad mein", "rehne do", "nai", "nhi",
            // Telugu
            "సరే కాదు", "చేయొద్దు", "చేయకండి", "వద్దండి", "ఆగండి", "తర్వాత చేయి", "ఇప్పుడు కాదు",
            "sare kaadu", "cheyyoddu", "vaddandi", "tarvata chey",
        )) assertEquals(NO, Confirm.read(s), s)
    }

    @Test fun politeYesIsStillYes() {
        for (s in listOf("అవునండి", "సరేనండి", "చేయండి", "हाँ जी", "जी हाँ", "कर दो", "haan ji", "avunandi",
            "haan karo na", "ok, now do it", "yes, noted")) {
            assertEquals(YES, Confirm.read(s), s)
        }
    }

    @Test fun wordsThatOnlyLookLikeNoAreNotNo() {
        // "noted", "now", "nothing" and "know" are not "not"/"no".
        for (s in listOf("yes noted", "yes now", "ok I know")) assertEquals(YES, Confirm.read(s), s)
        assertEquals(UNCLEAR, Confirm.read("nothing"))
    }
}
