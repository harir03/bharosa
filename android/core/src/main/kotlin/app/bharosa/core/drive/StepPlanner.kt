package app.bharosa.core.drive

import app.bharosa.core.access.Guard
import app.bharosa.core.fix.Tri
import app.bharosa.core.model.Json

/** One step the model (or the local route) proposes. Actions: tap, search, scroll, back, open, ask, done, handover. */
data class Proposal(val action: String, val target: String = "", val say: String = "") {
    companion object {
        val ACTIONS = setOf("tap", "search", "scroll", "back", "open", "ask", "done", "handover")

        /** The model's JSON reply, or null when it is not one object with a known action. */
        fun parse(reply: String?): Proposal? {
            val o = reply?.let { Json.firstObject(it) } ?: return null
            val a = (o["action"] as? String)?.trim()?.lowercase() ?: return null
            if (a !in ACTIONS) return null
            val target = when (val t = o["target"]) { is String -> t.trim(); is Number -> t.toInt().toString(); else -> "" }
            return Proposal(a, target, (o["say"] as? String)?.trim().orEmpty())
        }
    }
}

/** What the screen side does next. */
sealed class StepNext {
    /** Launch [app]; then read the new page. */
    data class Open(val app: BookApp, val say: Tri) : StepNext()
    /** Scrolling changes nothing, so it runs without asking. */
    data class Scroll(val page: String) : StepNext()
    /**
     * Show [describe] and wait for the person's "Do it" (tap or a spoken yes).
     * Before acting, the page must still be [page] (StepPage.samePage).
     */
    data class Confirm(val action: String, val target: String, val describe: Tri, val page: String) : StepNext()
    /** Ask the person; their spoken or typed answer goes back to the model. */
    data class Ask(val say: Tri) : StepNext()
    /** Stopped for now; the person can answer, press Speak, or Stop. */
    data class Pause(val why: Tri) : StepNext()
    /** Over. [handedOver]: an app the rest of which is the person's to do. */
    data class End(val say: Tri, val handedOver: Boolean = false) : StepNext()
}

/**
 * Does a task in another app one step at a time: read the page, let the
 * model (Gemma, on the phone) or the local route propose one step, check
 * it, show it, and act only after the person says "Do it". Then wait for
 * the page to settle and go again. Pure logic; app/access/StepRunner.kt
 * reads the screen, asks the model and presses.
 *
 * Stops: 30 steps, 5 minutes, a private page, the same step twice on the
 * same page (no progress), a page that changed between the yes and the
 * press, a handed-over app (payments, banks, the store). Never taps what
 * StepPage left unnumbered (pay, send, delete, install, sign in).
 */
class StepPlanner(val goal: String, private val startMs: Long, private val lang: String = "en") {
    companion object {
        const val MAX_STEPS = 30
        const val LIMIT_MS = 5 * 60_000L
        private const val NONE = ""

        private val OPEN_WORDS = listOf("open", "launch", "start", "go to", "kholo", "khol", "chalu", "खोलो", "खोलिए", "खोल", "चालू",
            "తెరువు", "తెరవండి", "తెరిచి", "ఓపెన్", "terachu", "teravandi")
        private val SEARCH_EN = Regex("(?i)(?:search|find|look up|look for)\\s+(?:for\\s+)?(.{1,36}?)(?:\\s+(?:on|in)\\s+[\\p{L} ]+)?[.!]?$")
        private val SEARCH_HI = Regex("(?:पर|में|me|mein|par)\\s+(.{1,36}?)\\s+(?:खोजो|खोजिए|ढूंढो|ढूँढो|सर्च करो|search karo|dhundo|khojo)")
        private val SEARCH_TE = Regex("(?:లో|lo)\\s+(.{1,36}?)\\s+(?:వెతుకు|వెతకండి|సెర్చ్ చెయ్యి|సెర్చ్ చేయండి|vethuku|search cheyyi)")

        fun t(en: String, hi: String, te: String) = Tri(en, hi, te)
    }

    var app: BookApp? = null; private set
    var steps = 0; private set
    private var tries = 0
    private var last = NONE
    private val history = mutableListOf<String>()
    private var localQuery = ""
    private var localStep = 0

    /** What the model has seen and done so far, for its next prompt. */
    fun history(): List<String> = history.toList()

    fun overLimit(nowMs: Long) = steps + localStep >= MAX_STEPS || nowMs - startMs > LIMIT_MS

    /** The person answered a question (or added something): it goes to the model with the next page. */
    fun personSaid(text: String) {
        history += "person: " + text.take(300)
        tries = 0; localQuery = ""
    }

    /** The screen side tells what happened to the last step. */
    fun pressed(ok: Boolean) { history += if (ok) "phone: accepted, check the new page" else "phone: refused" }

    fun countModelStep() { steps++ }

    /**
     * The local route, no model needed: "open YouTube and search bhajans",
     * "YouTube खोलो", "యూట్యూబ్ తెరువు". Opens the app, types the words in
     * its search box and taps Search when the box is behind a button.
     */
    fun local(page: StepPage?): Proposal? {
        try {
            if (app == null && history.isEmpty()) {
                val (a, _) = AppBook.mentioned(goal) ?: return null
                val g = goal.lowercase()
                val opens = OPEN_WORDS.any { g.contains(it) }
                val term = listOf(SEARCH_EN, SEARCH_HI, SEARCH_TE).firstNotNullOfOrNull { it.find(goal)?.groupValues?.get(1)?.trim() }
                    ?.takeIf { it.isNotEmpty() && !Guard.risky(it) && !it.contains(Regex("[,.;!।]")) && !a.words.any { w -> it.lowercase() == w } }
                if (!opens && term == null) return null
                localQuery = term.orEmpty()
                localStep++
                return Proposal("open", a.name, "Opening ${a.name}")
            }
            val p = page ?: return null
            if (localQuery.isNotEmpty() && p.searchField != null) {
                val q = localQuery; localQuery = ""; localStep++
                return Proposal("search", q)
            }
            if (localQuery.isNotEmpty() && localStep == 1) {
                val hits = p.text.lines().filter { it.matches(Regex("[0-9]+ • (Search|search|खोजें|खोज|వెతకండి|వెతుకు)")) }
                if (hits.size == 1) { localStep++; return Proposal("tap", hits.single().substringBefore(" ")) }
            }
        } catch (_: RuntimeException) { }
        localQuery = ""
        return null
    }

    /**
     * Checks one proposal against the page it was made on. [pageNow] is
     * read again just now; [pageThen] is the text the proposal saw.
     */
    fun decide(p: Proposal, pageThen: String, pageNow: StepPage?): StepNext {
        history += "bharosa: ${p.action} ${p.target} ${p.say}".trim()
        val fingerprint = (app?.name ?: NONE) + pageThen + p.action + p.target
        tries = if (last == fingerprint) tries + 1 else 0
        last = fingerprint
        if (tries >= 1 && p.action != "ask") return StepNext.Pause(t(
            "That step changed nothing, so I stopped. Tell me what to do, or press Stop.",
            "उस कदम से कुछ नहीं बदला, इसलिए मैं रुक गया। बताइए क्या करूँ, या रोकें दबाइए।",          // needs native check
            "ఆ అడుగుతో ఏమీ మారలేదు, అందుకే ఆగాను. ఏం చేయాలో చెప్పండి, లేదా ఆపు నొక్కండి."))          // needs native check
        when (p.action) {
            "done", "handover" -> {
                if (app != null && !StepPage.samePage(pageNow, pageThen)) return StepNext.Pause(PAGE_MOVED)
                val words = p.say.ifBlank { "Done." }
                return StepNext.End(Tri(words, words, words), handedOver = p.action == "handover")
            }
            "ask" -> { val q = p.say.ifBlank { "What should I do next?" }; return StepNext.Ask(Tri(q, q, q)) }
            "open" -> {
                val a = AppBook.byName(p.target) ?: return StepNext.Pause(t(
                    "I can't find the app '${p.target}' on this phone.",
                    "इस फ़ोन पर '${p.target}' ऐप नहीं मिला।",                                                // needs native check
                    "ఈ ఫోన్‌లో '${p.target}' యాప్ కనిపించలేదు."))                                           // needs native check
                app = a
                return StepNext.Open(a, t("Opening ${a.name}.", "${a.name} खोल रहा हूँ।", "${a.name} తెరుస్తున్నాను."))  // needs native check (hi, te)
            }
        }
        if (!StepPage.samePage(pageNow, pageThen)) return StepNext.Pause(PAGE_MOVED)
        val now = pageNow!!
        if (app == null) return StepNext.Pause(t(
            "Please tell me which app to open first.", "पहले बताइए कौन-सा ऐप खोलूँ।", "ముందు ఏ యాప్ తెరవాలో చెప్పండి."))   // needs native check (hi, te)
        return when (p.action) {
            "scroll" -> if (now.scroll != null) StepNext.Scroll(pageThen) else StepNext.Pause(t(
                "There is nothing to scroll on this page.", "इस पेज पर स्क्रॉल करने को कुछ नहीं है।", "ఈ పేజీలో స్క్రోల్ చేయడానికి ఏమీ లేదు."))  // needs native check (hi, te)
            "tap" -> {
                val line = pageThen.lines().firstOrNull { it.startsWith(p.target + " • ") }
                if (p.target !in now.targets || line == null) StepNext.Pause(t(
                    "I can't find that button on this page.", "इस पेज पर वह बटन नहीं मिला।", "ఈ పేజీలో ఆ బటన్ కనిపించలేదు."))   // needs native check (hi, te)
                else {
                    val what = line.substringAfter(" • ").removeSuffix(" [on]")
                    StepNext.Confirm("tap", p.target, t("Tap '$what'?", "'$what' दबाऊँ?", "'$what' నొక్కనా?"), pageThen)  // needs native check (hi, te)
                }
            }
            "search" -> if (now.searchField == null || p.target.isBlank() || Guard.risky(p.target)) StepNext.Pause(t(
                "I can't find a search box here.", "यहाँ खोजने का डिब्बा नहीं मिला।", "ఇక్కడ సెర్చ్ బాక్స్ కనిపించలేదు."))   // needs native check (hi, te)
            else StepNext.Confirm("search", p.target, t("Type '${p.target}' in the search box?",
                "खोज में '${p.target}' लिखूँ?", "సెర్చ్‌లో '${p.target}' టైప్ చేయనా?"), pageThen)                          // needs native check (hi, te)
            "back" -> StepNext.Confirm("back", "", t("Go back one page?", "एक पेज पीछे जाऊँ?", "ఒక పేజీ వెనక్కి వెళ్ళనా?"), pageThen)  // needs native check (hi, te)
            else -> StepNext.Pause(t("I don't know how to do that step.", "वह कदम मुझे नहीं आता।", "ఆ అడుగు నాకు తెలియదు."))  // needs native check (hi, te)
        }
    }

    /** The person pressed into another app on their own (or an app we opened is handed over). */
    fun handOver(a: BookApp): StepNext.End = StepNext.End(t(
        "I opened ${a.name}. Payments and bank steps are yours to do, so I stop here.",
        "मैंने ${a.name} खोल दिया। पैसे और बैंक के कदम आपके हैं, इसलिए मैं यहीं रुकता हूँ।",                         // needs native check
        "${a.name} తెరిచాను. డబ్బు, బ్యాంక్ అడుగులు మీవి, అందుకే ఇక్కడ ఆగుతాను."), handedOver = true)              // needs native check

    private val PAGE_MOVED = t(
        "The page changed, so I did nothing. Look at the screen, then tell me what to do.",
        "पेज बदल गया, इसलिए मैंने कुछ नहीं किया। स्क्रीन देखिए, फिर बताइए क्या करूँ।",                              // needs native check
        "పేజీ మారింది, అందుకే ఏమీ చేయలేదు. స్క్రీన్ చూసి, ఏం చేయాలో చెప్పండి.")                                   // needs native check
}

/** Stop words while a task runs: the person can say these at any time. */
object StepWords {
    private val STOP = listOf("stop", "cancel", "enough", "ruko", "bas", "band karo", "रुको", "बस", "बंद करो", "ఆపు", "ఆపండి", "చాలు", "aapu", "chaalu")
    private val DO_IT = listOf("do it", "yes", "ok", "okay", "haan", "ha", "हाँ", "हां", "करो", "avunu", "sare", "అవును", "సరే", "చేయి", "చెయ్యి")

    fun isStop(text: String): Boolean = norm(text).let { t -> STOP.any { t == it || t.startsWith("$it ") || t.endsWith(" $it") } }
    fun isDoIt(text: String): Boolean = norm(text) in DO_IT

    private fun norm(s: String) = s.lowercase().replace(Regex("[.!?।,]"), " ").trim().replace(Regex("\\s+"), " ")
}
