package app.bharosa.core.qa

import app.bharosa.core.Confirm
import app.bharosa.core.Confirm.Answer.NO
import app.bharosa.core.Confirm.Answer.UNCLEAR
import app.bharosa.core.Confirm.Answer.YES
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tester round 3 (candidate/1 at 01b4722): fresh spoken answers to "shall I?"
 * after the c901a2f / c7a85e3 fixes. Inputs were written by the tester, not a
 * native speaker. // needs native check
 */
class Round3ConfirmTest {

    private fun expect(want: Confirm.Answer, vararg said: String) {
        for (s in said) assertEquals(want, Confirm.read(s), "\"$s\"")
    }

    @Test fun mixedYesThenNoIsNo() = expect(NO,
        "haan... nahin", "हाँ... नहीं", "అవును... వద్దు", "yes no", "no no yes", "nahi, haan karo",
        "yes, but not this", "hold on yes", "sare, kaani taruvata")

    @Test fun deferralsAreNo() = expect(NO,
        "abhi nahi", "baad me karna", "ఇప్పుడు వద్దు", "తర్వాత చూద్దాం", "wait a minute", "ruko zara", "later please")

    @Test fun teluguJoinedDontIsNo() = expect(NO, "pettoddu", "పెట్టొద్దు", "cheyyavaddu", "చేయొద్దండి")

    @Test fun laughterIsNeverYes() = expect(UNCLEAR, "ha ha", "haha", "हाहा", "హహహ", "హా హా", "hahaha")

    @Test fun plainAndPoliteYes() = expect(YES,
        "ha", "haan haan", "jee haan", "जी हाँ बिल्कुल", "ठीक है", "theek hai ji", "సరే అండి",
        "అలాగే చేయండి", "avunu andi", "చేయండి సార్", "yes please", "हाँ कर दीजिए", "sare cheyyi", "abhi karo", "haan karo na")

    @Test fun waitingWordsAreNotYes() = expect(UNCLEAR, "ek minute", "one second", "kal karna", "can't say", "hmm")

    /**
     * Hindi puts "na"/"ना" before the verb to mean "don't": "ना करो", "ऐसा ना
     * करो", "na karo" all mean "don't do it". Confirm leaves Roman "na" out on
     * purpose ("haan karo na" is a yes), so "karo"/"करो" makes these YES and the
     * fix runs after the person said not to.
     */
    @Ignore("BUG: \"na karo\", \"ना करो\", \"ऐसा ना करो\" read as YES; a 'na' before the verb is a no")
    @Test fun naBeforeTheVerbIsNo() = expect(NO, "na karo", "ना करो", "ऐसा ना करो", "na kijiye", "ना कीजिए")

    /**
     * Common ways to say yes that come back UNCLEAR, so the request ends with
     * nothing changed and the person has to start again. Safe, but a polite
     * elder will hit it: Devanagari and Telugu "OK" as speech engines spell it,
     * "thik hai", "haanji", "kar dijiye", "అలాగే", "చేసేయండి", "yeah", "sure".
     */
    @Ignore("BUG (safe side): common polite yes reads UNCLEAR: ओके, ఓకే, thik hai, haanji, हाँजी, kar dijiye, कर दीजिए, అలాగే, చేసేయండి, yeah, sure")
    @Test fun commonPoliteYesIsYes() = expect(YES,
        "ओके", "ఓకే", "thik hai", "haanji", "हाँजी", "kar dijiye", "कर दीजिए", "అలాగే", "చేసేయండి", "yeah", "sure")
}
