package app.bharosa.core.ui

import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.ScamCheck
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CheckVerdictTest {
    @Test fun scamIsRedWithItsReasons() {
        val r = ScamCheck.check("Your KYC expires today. Click bit.ly/x2 or your account will be blocked. Share the OTP now.")
        val v = CheckVerdict.of(r)
        assertEquals(Tone.BAD, v.tone)
        assertEquals("Looks like a scam", v.title.en)
        assertTrue(v.reasons.isNotEmpty())
    }

    @Test fun noSignsIsNeverSafe() {
        val v = CheckVerdict.of(ScamCheck.check("See you at the temple at 6."))
        assertEquals(Tone.PLAIN, v.tone)
        val all = listOf(v.title) + v.reasons
        assertFalse(all.any { Regex("\\bsafe\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.en) })
        assertTrue(v.reasons.contains(ScreenWords.STILL_ASK))
    }

    @Test fun aiPhotoIsAmber() {
        val v = CheckVerdict.of(AiCheck.Result(AiCheck.Verdict.MADE_BY_AI, "Imagen", listOf("trainedAlgorithmicMedia")))
        assertEquals(Tone.WARN, v.tone)
        assertEquals("Probably made by AI", v.title.en)
        assertTrue(v.reasons.any { "Imagen" in it.en })
        val none = CheckVerdict.of(AiCheck.Result(AiCheck.Verdict.NO_LABEL, null, emptyList()))
        assertEquals(Tone.PLAIN, none.tone)
        assertEquals(ScreenWords.NO_AI_LABEL, none.title)
    }
}
