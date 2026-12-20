package app.bharosa.core.ui

import app.bharosa.core.flow.Words
import app.bharosa.core.model.Json

/**
 * "What I did", read back from files/steps.jsonl (ui/StepLog): one entry per
 * finished request, from its meter line ("meter":true: request, recipe, ending)
 * and the sentence its HEARD line carries. Lines that do not parse are skipped.
 */
object ActivityLog {

    data class Entry(
        val request: Int,
        val atMillis: Long,
        /** The words heard or typed, when the HEARD line had them in quotes. */
        val heard: String?,
        /** RecipeId name, or null when nothing was picked. */
        val recipe: String?,
        /** core.flow.Ending name. */
        val ending: String,
        val totalMs: Double?,
    ) {
        /** Endings that changed something on the phone. */
        val changed: Boolean get() = ending in CHANGED
    }

    private val CHANGED = setOf("FIXED", "DONE", "MIXED")
    private val QUOTED = Regex("\"(.+?)\"")

    /**
     * Newest first, at most [limit]. Each meter line takes the sentence of the
     * HEARD line before it (request numbers restart with the app, so they are
     * not used to join). Requests that never finished (no meter line) are left out.
     */
    fun parse(lines: List<String>, limit: Int = 50): List<Entry> {
        var heard: String? = null
        val out = mutableListOf<Entry>()
        for (raw in lines) {
            val o = try { Json.firstObject(raw) } catch (_: Exception) { null } ?: continue
            if (o["meter"] == true) {
                val n = (o["request"] as? Number)?.toInt() ?: continue
                val ending = o["ending"] as? String ?: continue
                out += Entry(n, (o["t"] as? Number)?.toLong() ?: 0L, heard, o["recipe"] as? String, ending, (o["totalMs"] as? Number)?.toDouble())
                heard = null
                continue
            }
            if (o["stage"] == "HEARD") heard = (o["text"] as? String)?.let { QUOTED.find(it)?.groupValues?.get(1) }
        }
        return out.asReversed().take(limit)
    }

    /** One short line for how a request ended, for "What I did". Hindi and Telugu: needs native check. */
    fun status(ending: String): Words = when (ending) {
        "FIXED", "DONE" -> Words("Done", "हो गया", "అయిపోయింది")
        "MIXED" -> Words("Partly done", "कुछ हो गया", "కొంత అయింది")                                       // needs native check
        "OPENED_PAGE" -> Words("Page opened for you to finish", "पेज खुला, आप पूरा कीजिए", "పేజీ తెరిచాను, మీరు పూర్తి చేయండి")  // needs native check
        "NO_FAULT" -> Words("Nothing was wrong", "कोई गड़बड़ी नहीं थी", "ఏ సమస్యా లేదు")                            // needs native check
        "DECLINED" -> Words("You said no", "आपने मना किया", "మీరు వద్దన్నారు")                                    // needs native check
        "UNDONE" -> Words("Put back", "वापस कर दिया", "వెనక్కి పెట్టాను")                                         // needs native check
        "VERIFY_FAILED", "NOT_DONE", "ERROR" -> Words("Did not work", "नहीं हुआ", "కాలేదు")                        // needs native check
        "ANSWERED" -> Words("Answered", "जवाब दिया", "జవాబిచ్చాను")                                             // needs native check
        else -> Words("Nothing changed", "कुछ नहीं बदला", "ఏమీ మారలేదు")                                         // needs native check
    }
}
