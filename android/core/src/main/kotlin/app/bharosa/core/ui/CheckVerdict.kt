package app.bharosa.core.ui

import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.ScamCheck
import app.bharosa.core.check.ScreenVerdict
import app.bharosa.core.flow.Words

/**
 * The verdict box on the result sheet for the scam check and AI-or-not. It never
 * says "safe": the best a check can say is that it found no signs, and the
 * sheet always offers to ask a trusted person.
 */
data class Verdict(val title: Words, val tone: Tone, val reasons: List<Words>)

object CheckVerdict {
    fun of(r: ScamCheck.Result): Verdict = when (r.verdict) {
        ScamCheck.Verdict.LIKELY_SCAM -> Verdict(ScreenWords.LOOKS_LIKE_SCAM, Tone.BAD, r.signs.map { it.say })
        ScamCheck.Verdict.CAREFUL -> Verdict(ScreenWords.BE_CAREFUL, Tone.WARN, r.signs.map { it.say })
        ScamCheck.Verdict.NO_SIGNS -> Verdict(ScreenWords.NO_SIGNS, Tone.PLAIN, listOf(ScreenWords.STILL_ASK))
    }

    private val LABEL = Words("It carries an \"AI generated\" label", "इसमें \"AI से बना\" का निशान है", "ఇందులో \"AI తో చేసింది\" అనే గుర్తు ఉంది")   // needs native check
    private val EDIT_LABEL = Words("It carries an \"edited with AI\" label", "इसमें \"AI से बदला\" का निशान है", "ఇందులో \"AI తో మార్చింది\" అనే గుర్తు ఉంది")  // needs native check
    private val LOST = Words(
        "Labels are lost on WhatsApp and in screenshots",
        "WhatsApp और स्क्रीनशॉट में निशान मिट जाते हैं",                                   // needs native check
        "WhatsApp, స్క్రీన్‌షాట్‌లలో గుర్తులు పోతాయి")                                         // needs native check

    private fun tool(t: String?) = t?.let { Words("Made with $it", "$it से बना", "$it తో చేసింది") }   // needs native check

    fun of(r: AiCheck.Result): Verdict = when (r.verdict) {
        AiCheck.Verdict.MADE_BY_AI -> Verdict(ScreenWords.PROBABLY_AI, Tone.WARN, listOfNotNull(LABEL, tool(r.tool)))
        AiCheck.Verdict.EDITED_WITH_AI -> Verdict(ScreenWords.EDITED_AI, Tone.WARN, listOfNotNull(EDIT_LABEL, tool(r.tool)))
        AiCheck.Verdict.CREDENTIALS_NO_AI, AiCheck.Verdict.NO_LABEL -> Verdict(ScreenWords.NO_AI_LABEL, Tone.PLAIN, listOf(LOST, ScreenWords.STILL_ASK))
        AiCheck.Verdict.NOT_AN_IMAGE -> Verdict(ScreenWords.CANT_CHECK, Tone.PLAIN, listOf(AiCheck.words(r)))
    }

    /**
     * A check of another app's screen (core/check/ScreenJudge): its own title,
     * the tone from its level, and as reasons the scam signs found (else the
     * scam line) followed by the AI line, when one was asked for.
     */
    fun of(v: ScreenVerdict): Verdict {
        val tone = when (v.level) {
            ScreenVerdict.Level.DANGER -> Tone.BAD
            ScreenVerdict.Level.CAREFUL -> Tone.WARN
            ScreenVerdict.Level.NO_SIGNS, ScreenVerdict.Level.CANNOT_READ -> Tone.PLAIN
        }
        val signs = v.scam?.signs.orEmpty().map { it.say }
        // With a scam result the first line is its spoken paragraph; the signs say the same, shorter.
        val reasons = if (signs.isNotEmpty()) signs + v.lines.drop(1) else v.lines
        return Verdict(v.title, tone, reasons)
    }

    /**
     * A shared recording (core/check/RecordingCheck): never "real" or "safe". The title
     * says Bharosa can't tell (or that the file says AI made it); the reasons are the
     * caption's scam signs, if any came, then "can't tell" and the voice-clone tip.
     */
    fun of(r: app.bharosa.core.check.RecordingCheck.Result): Verdict {
        val ai = r.labels.label == app.bharosa.core.check.RecordingCheck.Label.MADE_BY_AI
        val scamTone = when (r.scam?.verdict) {
            app.bharosa.core.check.ScamCheck.Verdict.LIKELY_SCAM -> Tone.BAD
            app.bharosa.core.check.ScamCheck.Verdict.CAREFUL -> Tone.WARN
            else -> null
        }
        val tone = scamTone ?: if (ai) Tone.WARN else Tone.PLAIN
        val title = when {
            scamTone == Tone.BAD -> ScreenWords.LOOKS_LIKE_SCAM
            ai -> app.bharosa.core.check.RecordingCheck.AI_TITLE
            else -> app.bharosa.core.check.RecordingCheck.CANT_TELL_TITLE
        }
        val first = if (ai) app.bharosa.core.check.RecordingCheck.madeByAi(r.kind, r.labels.tool) else app.bharosa.core.check.RecordingCheck.cantTell(r.kind)
        val signs = r.scam?.signs?.map { it.say }.orEmpty()
        return Verdict(title, tone, signs + first + app.bharosa.core.check.RecordingCheck.VOICE_TIP)
    }
}
