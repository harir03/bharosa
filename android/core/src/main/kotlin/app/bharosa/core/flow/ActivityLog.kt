package app.bharosa.core.flow

import app.bharosa.core.Stage
import app.bharosa.core.model.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * "What I did today" (built 20 Dec): reads files/steps.jsonl, the same lines
 * the step readout shows (Step.toJsonLine), and turns them into plain entries:
 * what changed, when, how the person said yes, until when Undo works, or the
 * Settings page left open for them. Scam and AI warnings and the refusals
 * (money, banks, codes) are listed too, so a son or daughter looking at the
 * phone later sees everything Bharosa did and did not do.
 *
 * The log has no request ids, so a request is read from its HEARD line to its
 * "Total:" line. Meter lines are skipped. A broken line is skipped, never thrown.
 */
object ActivityLog {

    enum class Kind {
        /** A setting or task was changed or done. */
        CHANGED,
        /** A Settings page was opened for the person to finish. */
        OPENED,
        /** A change was put back by Undo. */
        UNDONE,
        /** A scam or AI warning was given. */
        WARNING,
        /** Bharosa refused (money, a bank, a code). */
        REFUSED,
        /** A message to a trusted person was prepared (the person pressed Send themselves). */
        ASKED,
    }

    enum class Approval { SPOKEN, TYPED, TAPPED, NONE }

    data class Entry(
        val atMillis: Long,
        val kind: Kind,
        /** RecipeId name, when a recipe did it. */
        val recipe: String?,
        /** The log's own line for what happened (English readout; the UI shows the recipe's label beside it). */
        val what: String,
        /** What the person asked, as heard. */
        val heard: String? = null,
        val approval: Approval = Approval.NONE,
        /** The words of a spoken or typed yes. */
        val yesWords: String? = null,
        /** Undo can still put this back until this time (null: no undo, or already put back). */
        val undoUntil: Long? = null,
        /** For [Kind.OPENED]: the page that was opened. */
        val openTarget: String? = null,
        val undone: Boolean = false,
    ) {
        fun undoOpen(now: Long): Boolean = !undone && undoUntil != null && now < undoUntil
    }

    /** Same window as Flow.UNDO_ASK_AFTER_MS: after it Undo still asks a yes first, so the list stops offering it. */
    const val UNDO_WINDOW_MS = Flow.UNDO_ASK_AFTER_MS

    /** Recipes whose fix has no undo (app Recipes.kt has no undo() for them). */
    val NO_UNDO = setOf("MESSAGES_LATE", "DATA_SAVER", "PHONE_FULL", "CALENDAR_ADD", "NAVIGATE")

    private val PICKED_ONE = Regex("^Picked: ([A-Z_]+)\\b")
    private val PART = Regex("^Part \\d+ of \\d+: ([A-Z_]+)\\b")
    private val HEARD_TEXT = Regex("^Heard \\(([^)]*)\\): \"(.*)\"")
    private val ANSWER = Regex("^YES \\((voice|typed|tap)(?: \"(.*)\")?\\)")
    private val UNDO_DONE = Regex("^([A-Z_]+): Done: (.*)")
    private val SCAM = Regex("^Scam check: (LIKELY_SCAM|CAREFUL)\\b")
    private val AI = Regex("^AI check: (MADE_BY_AI|EDITED_WITH_AI)\\b")
    private const val REFUSED_MARK = "Bharosa does not help with these"
    private const val ASKED_MARK = "Trusted: "

    fun parse(lines: Sequence<String>, noUndo: Set<String> = NO_UNDO): List<Entry> {
        val out = mutableListOf<Entry>()
        /** Which request each entry came from (one per HEARD line), for "only the last request can be undone". */
        val reqOf = mutableListOf<Int>()
        var req = 0
        fun add(e: Entry) { out += e; reqOf += req }
        var heard: String? = null
        var recipe: String? = null
        var approval = Approval.NONE
        var yesWords: String? = null
        for (raw in lines) {
            val o = runCatching { Json.parse(raw.trim()) as? Map<*, *> }.getOrNull() ?: continue
            if (o["meter"] == true) continue
            val t = (o["t"] as? Double)?.toLong() ?: continue
            val stage = runCatching { Stage.valueOf(o["stage"] as? String ?: "") }.getOrNull() ?: continue
            val text = o["text"] as? String ?: continue
            when (stage) {
                Stage.HEARD -> {
                    heard = HEARD_TEXT.find(text)?.groupValues?.get(2) ?: text
                    req++
                    recipe = null; approval = Approval.NONE; yesWords = null
                }
                Stage.PICKED -> {
                    PICKED_ONE.find(text)?.let { recipe = it.groupValues[1] }
                    if (REFUSED_MARK in text) add(Entry(t, Kind.REFUSED, null, "Refused: money, a bank or a code", heard))
                }
                Stage.ANSWER -> {
                    val m = ANSWER.find(text)
                    if (m != null) {
                        approval = when (m.groupValues[1]) { "voice" -> Approval.SPOKEN; "typed" -> Approval.TYPED; else -> Approval.TAPPED }
                        yesWords = m.groupValues[2].ifEmpty { null }
                    }
                }
                Stage.FIX -> {
                    when {
                        text.startsWith("Done: ") -> add(Entry(t, Kind.CHANGED, recipe, text.removePrefix("Done: "), heard, approval, yesWords,
                            undoUntil = if (recipe != null && recipe !in noUndo) t + UNDO_WINDOW_MS else null))
                        text.startsWith("Opened page: ") -> add(Entry(t, Kind.OPENED, recipe, text.removePrefix("Opened page: "), heard, approval, yesWords,
                            openTarget = text.removePrefix("Opened page: ")))
                    }
                    approval = Approval.NONE; yesWords = null    // the next part asks its own yes
                }
                Stage.UNDO -> UNDO_DONE.find(text)?.let { m ->
                    val r = m.groupValues[1]
                    val i = out.indexOfLast { it.kind == Kind.CHANGED && it.recipe == r && !it.undone }
                    if (i >= 0) out[i] = out[i].copy(undone = true, undoUntil = null)
                    add(Entry(t, Kind.UNDONE, r, m.groupValues[2], heard))
                }
                Stage.INFO -> {
                    PART.find(text)?.let { recipe = it.groupValues[1] }
                    when {
                        SCAM.containsMatchIn(text) || AI.containsMatchIn(text) -> add(Entry(t, Kind.WARNING, null, text.substringBefore(" · "), heard))
                        text.startsWith(ASKED_MARK) -> add(Entry(t, Kind.ASKED, null, text.removePrefix(ASKED_MARK), heard))
                        text.startsWith("Total: ") -> { heard = null; recipe = null; approval = Approval.NONE; yesWords = null }
                    }
                }
                else -> {}
            }
        }
        // Only the last request that changed something can be undone (Flow keeps that one request's
        // changes), and not after an Undo has run since.
        val newest = out.indexOfLast { it.kind == Kind.CHANGED || it.kind == Kind.UNDONE }
        val undoReq = if (newest >= 0 && out[newest].kind == Kind.CHANGED) reqOf[newest] else -1
        return out.mapIndexed { i, e ->
            if (e.kind == Kind.CHANGED && e.undoUntil != null && reqOf[i] != undoReq) e.copy(undoUntil = null) else e
        }
    }

    /** Entries from the local day of [now], newest first. */
    fun today(entries: List<Entry>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Entry> {
        val day = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
        return entries.filter { LocalDate.ofInstant(Instant.ofEpochMilli(it.atMillis), zone) == day }.sortedByDescending { it.atMillis }
    }

    /** The line Bharosa says for one entry, in the person's language (recipe label from the app). */
    fun say(e: Entry, label: Words?, time: String): Words {
        val what = label ?: Words(e.what, e.what, e.what)
        return when (e.kind) {
            Kind.CHANGED -> Words("At $time: ${what.en}.", "$time बजे: ${what.hi}।", "$time కి: ${what.te}.")
            Kind.OPENED -> Words("At $time I opened a page for you: ${what.en}.", "$time बजे मैंने आपके लिए एक पेज खोला: ${what.hi}।",   // needs native check
                "$time కి మీ కోసం ఒక పేజీ తెరిచాను: ${what.te}.")                                                                  // needs native check
            Kind.UNDONE -> Words("At $time I put back: ${what.en}.", "$time बजे वापस किया: ${what.hi}।", "$time కి వెనక్కి మార్చాను: ${what.te}.") // needs native check
            Kind.WARNING -> Words("At $time I warned you about a message or photo.", "$time बजे मैंने एक संदेश या फ़ोटो के बारे में सावधान किया।", // needs native check
                "$time కి ఒక సందేశం లేదా ఫోటో గురించి హెచ్చరించాను.")                                                                  // needs native check
            Kind.REFUSED -> Words("At $time I said no to something about money, a bank or a code.", "$time बजे पैसे, बैंक या कोड वाली बात के लिए मना किया।", // needs native check
                "$time కి డబ్బు, బ్యాంక్ లేదా కోడ్ విషయంలో వద్దన్నాను.")                                                                      // needs native check
            Kind.ASKED -> Words("At $time I got a message ready for someone you trust.", "$time बजे आपके भरोसेमंद व्यक्ति के लिए संदेश तैयार किया।", // needs native check
                "$time కి మీరు నమ్మే వారికి సందేశం సిద్ధం చేశాను.")                                                                       // needs native check
        }
    }

    /** How the yes was given, for the list. */
    fun approvalWords(a: Approval): Words = when (a) {
        Approval.SPOKEN -> Words("You said yes", "आपने हाँ कहा", "మీరు అవును అన్నారు")                 // needs native check
        Approval.TYPED -> Words("You typed yes", "आपने हाँ लिखा", "మీరు అవును అని టైప్ చేశారు")         // needs native check
        Approval.TAPPED -> Words("You tapped Yes", "आपने हाँ दबाया", "మీరు అవును నొక్కారు")            // needs native check
        Approval.NONE -> Words("No yes needed", "हाँ की ज़रूरत नहीं थी", "అవును అవసరం లేదు")            // needs native check
    }

    /**
     * A row's heading in a list: the recipe's label when a recipe did it, else
     * what kind of thing happened (the log's own line is English only).
     */
    fun title(e: Entry, label: Words?): Words = label ?: when (e.kind) {
        Kind.WARNING -> Words("Warning about a message or photo", "संदेश या फ़ोटो पर चेतावनी", "సందేశం లేదా ఫోటోపై హెచ్చరిక")          // needs native check
        Kind.REFUSED -> Words("Said no: money, bank or code", "मना किया: पैसा, बैंक या कोड", "వద్దన్నాను: డబ్బు, బ్యాంక్ లేదా కోడ్")      // needs native check
        Kind.ASKED -> Words("Message for someone you trust", "भरोसेमंद के लिए संदेश", "నమ్మినవారికి సందేశం")                            // needs native check
        Kind.CHANGED, Kind.OPENED, Kind.UNDONE -> Words(e.what, e.what, e.what)
    }

    /** A row's short status line: how the yes was given for a change, else what became of it. */
    fun status(e: Entry): Words = when (e.kind) {
        Kind.CHANGED -> if (e.undone) PUT_BACK_LATER else approvalWords(e.approval)
        Kind.OPENED -> Words("Page opened for you to finish", "पेज खुला, आप पूरा कीजिए", "పేజీ తెరిచాను, మీరు పూర్తి చేయండి")        // needs native check
        Kind.UNDONE -> Words("Put back", "वापस कर दिया", "వెనక్కి పెట్టాను")                                                    // needs native check
        Kind.WARNING -> Words("I warned you", "मैंने सावधान किया", "హెచ్చరించాను")                                              // needs native check
        Kind.REFUSED -> Words("Nothing was changed", "कुछ नहीं बदला", "ఏమీ మార్చలేదు")                                          // needs native check
        Kind.ASKED -> Words("Ready for you to send", "आपके भेजने के लिए तैयार", "మీరు పంపడానికి సిద్ధం")                            // needs native check
    }

    private val PUT_BACK_LATER = Words("Changed, then put back", "बदला, फिर वापस किया", "మార్చాను, తర్వాత వెనక్కి పెట్టాను")   // needs native check
}
