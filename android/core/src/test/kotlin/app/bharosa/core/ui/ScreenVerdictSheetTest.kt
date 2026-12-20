package app.bharosa.core.ui

import app.bharosa.core.check.AiGuess
import app.bharosa.core.check.ImageOpinion
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.check.ScreenBlock
import app.bharosa.core.check.ScreenJudge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The result sheet's box for a check of another app's screen (CheckVerdict.of(ScreenVerdict)). */
class ScreenVerdictSheetTest {
    private val scamText = "URGENT: your SBI account will be blocked today. Share the OTP to update KYC: bit.ly/x1"

    @Test fun aScamScreenIsRedWithItsSignsAndKeepsTheWordsForTheSheetOnly() {
        val v = ScreenJudge.judge("com.whatsapp", ScreenAsk.SCAM, scamText, null, null, null)
        val box = CheckVerdict.of(v)
        assertEquals(Tone.BAD, box.tone)
        assertEquals(ScreenJudge.TITLE_DANGER, box.title)
        assertEquals(v.scam!!.signs.map { it.say }, box.reasons)
        // The words go to the sheet and a trusted person's message, never to the log line.
        assertEquals(scamText, v.text)
        assertTrue(!v.readout.contains("bit.ly"))
    }

    @Test fun isThisRealAddsTheAiLineAfterTheSigns() {
        val v = ScreenJudge.judge("com.whatsapp", ScreenAsk.BOTH, scamText, null, ImageOpinion(null, AiGuess.LIKELY_AI), "Gemma 4 E2B")
        val box = CheckVerdict.of(v)
        assertEquals(ScreenJudge.MAY_BE_AI, box.reasons.last())
    }

    @Test fun calmAndUnreadScreensArePlain() {
        val calm = CheckVerdict.of(ScreenJudge.judge("com.whatsapp", ScreenAsk.SCAM, "See you at the temple at 6.", null, null, null))
        assertEquals(Tone.PLAIN, calm.tone)
        assertEquals(1, calm.reasons.size)
        val blocked = ScreenJudge.blocked("com.bank", ScreenAsk.SCAM, ScreenBlock.PRIVATE_SCREEN)
        assertEquals(Tone.PLAIN, CheckVerdict.of(blocked).tone)
        assertEquals(ScreenJudge.TITLE_CANNOT, CheckVerdict.of(blocked).title)
        assertNull(blocked.text)
    }
}
