package app.bharosa.core.qa

import app.bharosa.core.Confirm
import app.bharosa.core.Confirm.Answer.NO
import app.bharosa.core.Confirm.Answer.UNCLEAR
import app.bharosa.core.Confirm.Answer.YES
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Tester: the spoken yes. A "no" anywhere in the answer must win; "no" inside another word must not. */
class ConfirmEdgeTest {

    @Test fun noInsideAYesSentenceWins() {
        for (s in listOf("yes but no", "yes, no", "ok wait", "okay stop", "yes don't", "yes, cancel it",
            "haan nahi", "haan, nahi nahi", "हाँ, नहीं", "हाँ मत करो", "theek hai ruko", "करो मत",
            "అవును... వద్దు", "సరే వద్దు", "sare kaadu", "avunu aagu", "no, don't do it", "don't do it")) {
            assertEquals(NO, Confirm.read(s), s)
        }
    }

    @Test fun noAsPartOfAnotherWordIsNotANo() {
        for (s in listOf("yes I know", "yes, now", "ok go ahead nobody minds", "yes, noted")) {
            assertNotEquals(NO, Confirm.read(s), s)
        }
        assertEquals(YES, Confirm.read("yes I know"))
        assertEquals(YES, Confirm.read("ok, now do it"))
    }

    @Test fun shortYesInsideALongerWordIsNotAYes() {
        // "ha" / "हा" must not fire inside "hath" / "हाथ", "ok" not inside "book"
        for (s in listOf("हाथ", "hath", "book", "yesterday", "okra", "sarelu")) assertEquals(UNCLEAR, Confirm.read(s), s)
    }

    @Test fun silenceAndNoiseAreUnclear() {
        for (s in listOf("", "   ", "hmm", "uh", "what?", "क्या?", "ఏంటి?")) assertEquals(UNCLEAR, Confirm.read(s), s)
    }

    /** Safe failure, kept as a record: a "no problem, go ahead" is read as NO, so nothing changes. */
    @Test fun noProblemIsReadAsNoWhichIsTheSafeSide() {
        assertEquals(NO, Confirm.read("no problem, go ahead"))
        assertEquals(NO, Confirm.read("haan, koi problem nahi"))
    }

    @Ignore("BUG: Confirm.read(\"do not do it\") returns YES: \"not\" is not a no-word and the phrase \"do it\" is a yes-word (core/Matcher.kt Confirm, yes list core/Matcher.kt:315-319, no list :320-324)")
    @Test fun doNotDoItIsNotAYes() {
        assertNotEquals(YES, Confirm.read("do not do it"))
        assertNotEquals(YES, Confirm.read("please do not do it"))
    }

    @Ignore("BUG: Confirm.read(\"haan nahin\") returns YES: the common Roman spelling \"nahin\" (and \"nahin\" alone) is not a no-word, so the yes wins (no list core/Matcher.kt:320-324)")
    @Test fun romanNahinIsANo() {
        assertNotEquals(YES, Confirm.read("haan nahin"))
        assertNotEquals(YES, Confirm.read("theek hai, nahin"))
    }

    @Ignore("BUG: Confirm.read(\"ok, not now\") returns YES: \"not\"/\"later\" are not no-words (no list core/Matcher.kt:320-324)")
    @Test fun notNowIsNotAYes() {
        assertNotEquals(YES, Confirm.read("ok, not now"))
        assertNotEquals(YES, Confirm.read("okay, later"))
    }
}
