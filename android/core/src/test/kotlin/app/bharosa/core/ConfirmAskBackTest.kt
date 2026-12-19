package app.bharosa.core

import app.bharosa.core.Confirm.Answer.NO
import app.bharosa.core.Confirm.Answer.UNCLEAR
import app.bharosa.core.Confirm.Answer.YES
import kotlin.test.Test
import kotlin.test.assertEquals

/** Review B7 and tester bug 1: a "what?" beside a yes is not a yes; "na" before the verb is a no. // needs native check */
class ConfirmAskBackTest {

    private fun expect(want: Confirm.Answer, vararg said: String) {
        for (s in said) assertEquals(want, Confirm.read(s), "\"$s\"")
    }

    @Test fun askingBackIsUnclear() = expect(UNCLEAR,
        "haan? kya?", "हाँ? क्या?", "हां क्या", "ha kya bola", "yes? what?", "ok what did you say", "avunu emi",
        "sare enti", "ఏంటి", "sorry?", "pardon", "haan phir se bolo", "సరే మళ్ళీ చెప్పు", "yes, repeat")

    @Test fun plainYesStaysYes() = expect(YES, "haan kar do", "theek hai", "haan karo na", "yes", "సరే", "हाँ कर दीजिए")

    @Test fun naBeforeTheVerbIsNo() = expect(NO, "na karo", "ना करो", "ऐसा ना करो", "na kijiye", "ना कीजिए")

    @Test fun noStillBeatsAskingBack() = expect(NO, "kya? nahi", "what? no")
}
