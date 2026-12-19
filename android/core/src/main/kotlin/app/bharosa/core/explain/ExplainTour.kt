package app.bharosa.core.explain

import app.bharosa.core.access.Box
import app.bharosa.core.access.Guard
import app.bharosa.core.access.Refusal
import app.bharosa.core.access.Screen
import app.bharosa.core.access.pick
import app.bharosa.core.drive.AppBook
import app.bharosa.core.drive.StepPage
import app.bharosa.core.fix.Tri
import app.bharosa.core.model.Json

/** One place on the screen to point at: a numbered button of the StepPage, its box, and the words to say. */
data class TourStop(val target: String, val box: Box, val say: String)

/**
 * What Bharosa says and points at for "what is this screen?". [intro] is said
 * first with no ring; then each stop is ringed and said, one after another.
 * [end]: the tour is only a line (private page, payment app, locked phone,
 * nothing to show) and nothing is pointed at.
 */
data class Tour(val intro: String, val stops: List<TourStop>, val fromModel: Boolean, val end: Boolean = false) {
    companion object {
        fun line(words: String) = Tour(words, emptyList(), fromModel = false, end = true)
    }
}

/**
 * Explaining a screen of another app: a tour of up to [MAX_STOPS] buttons.
 * With Gemma 4 E2B on the phone, the model picks the buttons and says what
 * each does, in the person's language ([SYSTEM], [SCHEMA], [user], read back
 * strictly by [parse]). Without it, [local] names the first numbered buttons
 * and the app. Pure logic; app/access/ExplainRunner.kt reads the screen,
 * asks the model and draws the rings.
 *
 * It only points: no stop ever presses anything. The numbers come from
 * StepPage, so pay/send/delete/sign-in buttons are never numbered and never
 * toured; long numbers are already [number]. A private page (password, OTP,
 * PIN, card) or a payment or bank app gets a fixed line and no tour.
 */
object ExplainTour {
    const val MAX_STOPS = 5
    const val MAX_OUTPUT_TOKENS = 256
    private const val MAX_SAY = 180
    private const val MAX_INTRO = 260

    val SYSTEM = """
        You explain one phone screen to an elderly person who is new to smartphones.
        You get the app's name, the language to answer in, and the page as lines:
        "3 • Chats" is a button with the number 3; "- Hello" is only text on the screen.
        Pick at most 5 numbered buttons that matter most, in the order a person would use them.
        For each, say in one short, plain sentence what pressing it does. Then one sentence on what this screen is for.
        Use simple everyday words. Never read out numbers, names of people, messages or anything private.
        Use only numbers that are on the page.
        Reply with one JSON object and nothing else:
        {"stops":[{"target":"3","say":"..."}],"summary":"..."}
    """.trimIndent()

    val SCHEMA = """{"type":"object","properties":{"stops":{"type":"array","maxItems":5,"items":{"type":"object","properties":{"target":{"type":"string"},"say":{"type":"string"}},"required":["target","say"]}},"summary":{"type":"string"}},"required":["stops","summary"]}"""

    /** The language line for the prompt. */
    fun language(lang: String): String = when (lang.lowercase().take(2)) {
        "hi" -> "Hindi, in Devanagari script"
        "te" -> "Telugu, in Telugu script"
        else -> "simple English"
    }

    fun user(app: String?, page: StepPage, lang: String): String = buildString {
        append("App: ").append(app ?: "unknown").append('\n')
        append("Answer in: ").append(language(lang)).append('\n')
        append("Page:\n").append(page.text.ifBlank { "(empty)" })
    }

    /** The app's name from AppBook, else the phone's own label for it, else null. */
    fun appName(pkg: String, phoneLabel: String? = null): String? =
        AppBook.byPackage(pkg)?.name ?: phoneLabel?.let(StepPage::clean)?.takeIf { it.isNotBlank() }?.take(40)

    /** A payment, bank or store app (AppBook hand-over, or a label that names money): never toured. */
    fun moneyApp(pkg: String, phoneLabel: String? = null): Boolean =
        AppBook.byPackage(pkg)?.handOver == true || (phoneLabel != null && AppBook.moneyLabel(phoneLabel))

    /**
     * The fixed line when this screen may not be toured at all, else null:
     * a locked phone, Bharosa itself, system screens, private pages, money apps.
     */
    fun refusal(s: Screen, lang: String, phoneLabel: String? = null): String? {
        val r = Guard.refuse(s)
        val t: Tri? = when (r) {
            null -> null
            Refusal.LOCKED, Refusal.SCREEN_OFF -> ExplainWords.LOCKED
            Refusal.PASSWORD_FIELD, Refusal.PRIVATE_SCREEN -> ExplainWords.PRIVATE
            Refusal.OWN_APP -> ExplainWords.NO_APP
            Refusal.BLOCKED_APP, Refusal.NOT_AN_APP_WINDOW -> ExplainWords.SYSTEM_SCREEN
        }
        if (t != null) return t.pick(lang)
        if (moneyApp(s.pkg, phoneLabel)) return ExplainWords.MONEY_APP.pick(lang)
        return null
    }

    /** The first line of the page for each target number, without the "N • " and the " [on]" mark. */
    fun labels(page: StepPage): LinkedHashMap<String, Pair<String, Boolean>> {
        val out = LinkedHashMap<String, Pair<String, Boolean>>()
        for (line in page.text.lines()) {
            val m = LINE.matchEntire(line.trim()) ?: continue
            val n = m.groupValues[1]
            if (n !in page.targets || n in out) continue
            var words = m.groupValues[2].trim()
            val on = words.endsWith("[on]")
            if (on) words = words.removeSuffix("[on]").trim()
            out[n] = words to on
        }
        return out
    }

    private val LINE = Regex("^(\\d+) • (.*)$")

    private fun boxOf(s: Screen, page: StepPage, target: String): Box? =
        page.targets[target]?.let { s.nodes.getOrNull(it) }?.box?.takeIf { !it.empty }

    /** A tour with no model: the app's name, then the first numbered buttons read out as they are. */
    fun local(s: Screen, page: StepPage, app: String?, lang: String): Tour {
        if (page.private) return Tour.line(ExplainWords.PRIVATE.pick(lang))
        val stops = ArrayList<TourStop>()
        for ((n, wordsOn) in labels(page)) {
            if (stops.size >= MAX_STOPS) break
            val (words, on) = wordsOn
            val plain = words.replace("[number]", "").trim()
            if (plain.length < 2) continue
            val box = boxOf(s, page, n) ?: continue
            val line = (if (on) ExplainWords.BUTTON_ON else ExplainWords.BUTTON).pick(lang).format(words.take(60))
            stops += TourStop(n, box, line)
        }
        if (stops.isEmpty()) return Tour.line(ExplainWords.NO_BUTTONS.pick(lang))
        val intro = if (app != null) ExplainWords.APP_INTRO.pick(lang).format(app) else ExplainWords.SCREEN_INTRO.pick(lang)
        return Tour(intro, stops, fromModel = false)
    }

    /**
     * The model's reply, read strictly: one object with "stops" (a list) and
     * "summary"; a stop whose number is not on the page, repeats an earlier
     * one or has no words is dropped; at most [MAX_STOPS]. Words are cleaned
     * like the page (no control characters, long numbers as [number]) and a
     * stop whose words look private (OTP, password, PIN…) is dropped. Null
     * when nothing usable is left, or the page is private.
     */
    fun parse(reply: String?, s: Screen, page: StepPage): Tour? {
        if (page.private) return null
        val o = reply?.let { Json.firstObject(it) } ?: return null
        val list = o["stops"] as? List<*> ?: return null
        val stops = ArrayList<TourStop>()
        for (item in list) {
            if (stops.size >= MAX_STOPS) break
            val m = item as? Map<*, *> ?: continue
            val target = when (val t = m["target"]) {
                is String -> t.trim()
                is Number -> t.toDouble().takeIf { it == Math.floor(it) }?.toLong()?.toString()
                else -> null
            } ?: continue
            if (target !in page.targets || stops.any { it.target == target }) continue
            val say = (m["say"] as? String)?.let(::cleanSay) ?: continue
            if (say.isEmpty() || Guard.private(say)) continue
            val box = boxOf(s, page, target) ?: continue
            stops += TourStop(target, box, say)
        }
        val summary = (o["summary"] as? String)?.let(::cleanSay)?.take(MAX_INTRO)?.takeIf { !Guard.private(it) }.orEmpty()
        if (stops.isEmpty() && summary.isEmpty()) return null
        return Tour(summary, stops, fromModel = true)
    }

    private fun cleanSay(s: String): String = StepPage.clean(s).replace(Regex("\\s+"), " ").trim().take(MAX_SAY)
}

/**
 * "Like Gemini: I point the camera, it sees it and says how it must be done."
 * The prompt for Gemma 4 E2B with one photo: what the thing is and how to use
 * it, in at most 3 short steps, in the person's language, as plain text.
 */
object CameraPrompt {
    const val MAX_OUTPUT_TOKENS = 120
    private const val MAX_CHARS = 600

    val SYSTEM = """
        You help an elderly person who is new to technology. They took a photo of something and want to know what it is and how to use it.
        Answer in plain text, no list symbols, no markdown: first one sentence saying what it is,
        then at most 3 short numbered steps on how to use it. Use simple everyday words.
        If the photo shows a card number, PIN, OTP, password, ID card or bank details, do not read them out; say only that it is private.
        If you cannot tell what it is, say so in one sentence and ask them to take the photo closer and in good light.
    """.trimIndent()

    fun user(lang: String): String = "Answer in ${ExplainTour.language(lang)}. What is this, and how do I use it?"

    /** The reply made safe to say: no markdown marks, digit runs (card, phone, account numbers) as [number], capped. Null if empty. */
    fun clean(reply: String?): String? {
        val t = reply ?: return null
        val out = t.replace(Regex("[*_#`>]+"), "")
            .replace(Regex("\\d[\\d \\-]{5,}\\d"), "[number]")
            .replace(Regex("[\\p{Cntrl}&&[^\\n]]"), " ")
            .lines().joinToString("\n") { it.trim().replace(Regex("\\s+"), " ") }
            .replace(Regex("\\n{2,}"), "\n").trim()
        return out.take(MAX_CHARS).takeIf { it.isNotBlank() }
    }
}
