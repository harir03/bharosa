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

    /** Review B2 probes: a yes with a deferral after it is not a yes. */
    @Test fun reviewB2DeferralsAreNo() {
        for (s in listOf("do it later", "theek hai baad mein", "sare tarvata", "haan lekin abhi nahin",
            "ippudu kaadu", "abhi nahin", "ok do it later", "हाँ लेकिन अभी नहीं", "సరే తర్వాత")) {
            assertEquals(NO, Confirm.read(s), s)
        }
    }

    /** Review B2: Telugu "don't" joined onto any verb (-oddu, -vaddu). // needs native check */
    @Test fun teluguJoinedDontIsNo() {
        for (s in listOf("చేయొద్దు", "cheyyoddu", "vaddu", "పెట్టొద్దు", "pettoddu", "మార్చొద్దు", "marchoddu",
            "చేయవద్దు", "cheyyavaddu", "pettavaddu", "చేయొద్దండి", "cheyyoddandi", "sare kani cheyyoddu")) {
            assertEquals(NO, Confirm.read(s), s)
        }
    }

    /** Review B2: laughter is asked again, never read as "ha" (yes). */
    @Test fun laughterIsUnclear() {
        for (s in listOf("ha ha ha", "haha", "ha ha", "hahaha", "hehe", "he he", "हा हा", "हाहा", "హహహ", "హ హ")) {
            assertEquals(UNCLEAR, Confirm.read(s), s)
        }
        // Laughter beside a no is still a no; a single "ha" or "haan haan" is still a yes.
        assertEquals(NO, Confirm.read("ha ha nahi"))
        assertEquals(YES, Confirm.read("ha"))
        assertEquals(YES, Confirm.read("haan haan"))
        assertEquals(YES, Confirm.read("ha karo"))
    }
}
