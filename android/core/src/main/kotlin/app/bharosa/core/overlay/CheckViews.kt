package app.bharosa.core.overlay

import app.bharosa.core.access.pick
import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.AiGuess
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.check.ScreenVerdict
import app.bharosa.core.trusted.TrustedReply

/**
 * What the check sheet over another app says (draft 4, frames 05 to 09),
 * from a [ScreenVerdict], the first trusted person and the language. Pure.
 * The verdict's own rules hold: nothing says "safe", the model only adds
 * warnings, the screen's own words are never shown or said.
 */
object CheckViews {
    const val ASK = "ask"
    const val ELSE = "else"
    const val BLOCK = "block"
    const val READ = "read"
    const val YES = "yes"
    const val NO = "no"
    const val BLOCK_NUMBER = "block_number"
    const val CALL = "call"

    /** 05: listening, or reading the screen, with the words heard. */
    fun reading(heard: String?, lang: String, listening: Boolean = false) =
        SheetView.Reading(heard, (if (listening) OverlayWords.LISTENING else OverlayWords.READING).pick(lang), busy = true)

    /** The main button: "Ask Ravi (son)", or "Ask someone you trust" with nobody saved. */
    fun askButton(who: Who?, lang: String) =
        Btn(ASK, who?.let { OverlayWords.ASK.pick(lang).format(it.label) } ?: OverlayWords.ASK_SOMEONE.pick(lang), Btn.Style.BLUE, Icon.ARROW)

    /** The picture on the screen was judged likely made by AI (a file label, or the model's look). */
    fun likelyAi(v: ScreenVerdict): Boolean =
        v.labels?.verdict == AiCheck.Verdict.MADE_BY_AI || v.labels?.verdict == AiCheck.Verdict.EDITED_WITH_AI || v.model?.ai == AiGuess.LIKELY_AI

    /** True when the sheet shows the photo check (amber, green or ink) rather than the scam check. */
    fun isAiView(v: ScreenVerdict): Boolean =
        v.ask == ScreenAsk.AI_IMAGE || (v.ask == ScreenAsk.BOTH && v.level != ScreenVerdict.Level.DANGER && likelyAi(v))

    /** 06 or 07: the verdict box and its buttons. */
    fun verdict(v: ScreenVerdict, who: Who?, lang: String): SheetView.Verdict {
        val read = Btn(READ, OverlayWords.READ_TO_ME.pick(lang), Btn.Style.PLAIN, Icon.PLAY)
        if (v.level == ScreenVerdict.Level.CANNOT_READ) return SheetView.Verdict(
            OverlayWords.SCREEN_CHECK.pick(lang), OverlayWords.NOT_CHECKED.pick(lang), Tone.INK,
            v.lines.map { firstSentence(it.get(lang)) }.take(2), null, false, null, listOf(read))
        if (isAiView(v)) {
            val (head, tone) = when {
                likelyAi(v) -> OverlayWords.LIKELY_AI to Tone.AMBER
                v.model?.ai == AiGuess.NO_SIGNS -> OverlayWords.NOTHING_AI to Tone.GREEN
                else -> OverlayWords.CANT_TELL to Tone.INK
            }
            return SheetView.Verdict(OverlayWords.PHOTO_CHECK.pick(lang), head.pick(lang), tone,
                v.lines.map { firstSentence(it.get(lang)) }.distinct().take(2),
                OverlayWords.NOT_SURE.pick(lang), false, askButton(who, lang), listOf(read))
        }
        val (head, tone) = when (v.level) {
            ScreenVerdict.Level.DANGER -> OverlayWords.LOOKS_SCAM to Tone.RED
            ScreenVerdict.Level.CAREFUL -> OverlayWords.BE_CAREFUL to Tone.AMBER
            else -> OverlayWords.NO_SIGNS to Tone.GREEN
        }
        val signs = v.scam?.signs.orEmpty().take(3).map { sentence(it.say.get(lang), lang) }
        val reasons = signs.ifEmpty { v.lines.map { firstSentence(it.get(lang)) }.take(2) }
        val warn = v.level == ScreenVerdict.Level.DANGER || v.level == ScreenVerdict.Level.CAREFUL
        val more = if (warn) listOf(
            Btn(ELSE, OverlayWords.SOMEONE_ELSE.pick(lang), Btn.Style.PLAIN, Icon.ARROW),
            Btn(BLOCK, OverlayWords.BLOCK.pick(lang), Btn.Style.PLAIN, Icon.BLOCK),
        ) else listOf(read)
        return SheetView.Verdict(OverlayWords.SCAM_CHECK.pick(lang), head.pick(lang), tone, reasons,
            (if (warn) OverlayWords.DONT_PAY else OverlayWords.NOT_SURE).pick(lang), warn, askButton(who, lang), more)
    }

    /** 08: before anything goes to [who]: what goes ([picture]: the screen's picture, else its words) and Yes or No. */
    fun sendAsk(who: Who, heard: String?, picture: Boolean, lang: String) = SheetView.SendAsk(
        OverlayWords.ASK_EYEBROW.pick(lang), who.label, OverlayWords.SEND_HEAD.pick(lang).format(who.first),
        (if (picture) OverlayWords.SCREEN_PICTURE else OverlayWords.SCREEN_WORDS).pick(lang), null,
        listOf(heard?.takeIf { it.isNotBlank() }?.let { OverlayWords.WITH_QUESTION.pick(lang).format(it) } ?: OverlayWords.CODES_HIDDEN.pick(lang),
            OverlayWords.YOU_PRESS_SEND.pick(lang)),
        Btn(YES, OverlayWords.YES_SEND.pick(lang), Btn.Style.GREEN, Icon.CHECK),
        Btn(NO, OverlayWords.NO.pick(lang), Btn.Style.RED, Icon.CROSS),
    )

    /** 09: [who]'s reply, sent the ask at [sentAt] (a clock time). Block is offered unless the reply says safe. */
    fun reply(who: Who, sentAt: String, words: String, lang: String): SheetView.Reply {
        val says = TrustedReply.says(words)
        val strip = when (says) {
            TrustedReply.Says.SCAM -> OverlayWords.SAYS_SCAM.pick(lang).format(who.first) to Tone.RED
            TrustedReply.Says.SAFE -> OverlayWords.SAYS_SAFE.pick(lang).format(who.first) to Tone.GREEN
            null -> null
        }
        val buttons = listOfNotNull(
            Btn(BLOCK_NUMBER, OverlayWords.BLOCK_NUMBER.pick(lang), Btn.Style.BLUE, Icon.BLOCK).takeIf { says != TrustedReply.Says.SAFE },
            Btn(CALL, OverlayWords.CALL.pick(lang).format(who.first), Btn.Style.PLAIN, Icon.ARROW),
        )
        return SheetView.Reply(OverlayWords.SENT_TO.pick(lang).format(who.first, sentAt),
            OverlayWords.REPLIED.pick(lang).format(who.label), words, strip?.first, strip?.second, buttons)
    }

    /** The step task's label: "FIND BHAJANS · STEP 2", from the goal said ("open YouTube and find bhajans"). */
    fun taskLabel(goal: String, step: Int, lang: String, total: Int? = null): String {
        val g = goal.trim().replace(Regex("\\s+"), " ")
        val part = g.split(Regex("(?i)\\s+(and|then)\\s+")).last().ifBlank { g }
        // Cut by the letters a reader sees, so an emoji or a Telugu letter with its vowel sign is never split.
        val ls = letters(part)
        val short = if (ls.size > 24) ls.take(23).joinToString("").trimEnd() + "…" else part
        val n = if (total != null && total >= step) OverlayWords.STEP_OF.pick(lang).format(step, total) else OverlayWords.STEP.pick(lang).format(step)
        return if (short.isEmpty()) n else "$short · $n"
    }

    /** The first sentence of a line, for a short reason. */
    fun firstSentence(s: String): String {
        val i = Regex("(?<=[.।?!])\\s").find(s)?.range?.first ?: return s.trim()
        return s.substring(0, i).trim()
    }

    /** A checklist reason as its own sentence: capital first letter, a full stop. */
    private fun sentence(s: String, lang: String): String {
        val t = s.trim().replaceFirstChar { it.uppercase() }
        val stop = if (lang.startsWith("hi")) "।" else "."
        return if (t.endsWith(".") || t.endsWith("।")) t else t + stop
    }
}
