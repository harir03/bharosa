package app.bharosa.core.trusted

import app.bharosa.core.Matcher
import app.bharosa.core.Step
import app.bharosa.core.model.Json

/**
 * The trusted person's answer (UI draft 4, frame 09). When Bharosa has
 * opened a message to a trusted person, it notes who and when (no message
 * words). If a message from that person then arrives within half an hour
 * (read from the notification, as the read-aloud already does), Bharosa
 * shows it over the app with a short verdict strip when it plainly says
 * scam or safe. Nothing is sent or pressed: Block only explains how, and
 * Call only opens the dialer. Pure; app/notify and app/access use it.
 */
data class AskRecord(
    val name: String,
    /** The [Relation] name, as saved in the trusted list. */
    val relation: String,
    /** The number with digits and a leading + only, for Call (it opens the dialer). */
    val digits: String,
    /** The app whose screen was checked, for Block (it explains how in that app). */
    val pkg: String,
    val atMillis: Long,
    /**
     * The messaging app Bharosa opened for the ask (WhatsApp, or the phone's SMS app).
     * Only that app's notifications can be the answer (review 20 Dec); empty: none can.
     */
    val via: String = "",
)

object TrustedReply {
    /** How long after the ask a message from that person counts as the answer. */
    const val WINDOW_MS = 30 * 60_000L

    enum class Says { SCAM, SAFE }

    fun encode(r: AskRecord): String =
        "{\"name\":${Step.jsonString(r.name)},\"relation\":${Step.jsonString(r.relation)},\"digits\":${Step.jsonString(r.digits)}," +
            "\"pkg\":${Step.jsonString(r.pkg)},\"at\":${r.atMillis},\"via\":${Step.jsonString(r.via)}}"

    /** Never throws: anything unreadable is null. */
    fun decode(s: String?): AskRecord? {
        val m = runCatching { Json.parse(s ?: return null) as? Map<*, *> }.getOrNull() ?: return null
        val name = (m["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val at = (m["at"] as? Number)?.toLong() ?: return null
        return AskRecord(name, m["relation"] as? String ?: "OTHER", m["digits"] as? String ?: "", m["pkg"] as? String ?: "", at, m["via"] as? String ?: "")
    }

    /**
     * True when a message from [sender], posted by the app [fromPkg], is the asked
     * person's answer: within [WINDOW_MS] of the ask, posted by the messaging app
     * Bharosa opened for the ask ([AskRecord.via]; any other app, or an app that
     * copies the name into its own notification, never counts), and the sender is
     * that person: their number's last ten digits when the phone shows a number,
     * else their whole saved name (the contact's name, which WhatsApp and the SMS
     * app show for a saved contact), word for word in any order. One word of the
     * name is not enough ("Ravi" for "Ravi Kumar", "Kumar Sir"), and a WhatsApp
     * profile name of someone not in contacts ("~Ravi Kumar") never counts. In a
     * group the message's own sender is the part before the comma.
     * Review 20 Dec: before, any app and any one word of the name counted.
     */
    fun fromAsked(sender: String?, fromPkg: String?, r: AskRecord, nowMs: Long): Boolean {
        if (sender.isNullOrBlank() || nowMs < r.atMillis || nowMs - r.atMillis > WINDOW_MS) return false
        if (r.via.isBlank() || fromPkg != r.via) return false
        val who = sender.substringBefore(',').trim()
        if (who.startsWith("~") || who.contains(" ~")) return false
        val digits = who.filter { it.isDigit() }
        val mine = r.digits.filter { it.isDigit() }
        if (digits.length >= 10) return mine.length >= 10 && digits.takeLast(10) == mine.takeLast(10)
        val said = Matcher.normalize(who).split(' ').filter { it.isNotEmpty() }.sorted()
        val name = Matcher.normalize(r.name).split(' ').filter { it.isNotEmpty() }.sorted()
        return name.isNotEmpty() && said == name
    }

    private fun words(s: String) = Matcher.normalize(s).split(' ').filter { it.isNotEmpty() }

    private val SAFE_NEGATED = listOf("not a scam", "not scam", "no scam", "isn't a scam", "isnt a scam", "is not a scam", "not fake", "not a fraud",
        "dhokha nahi", "dhoka nahi", "धोखा नहीं", "फ्रॉड नहीं", "नकली नहीं", "మోసం కాదు", "ఫేక్ కాదు", "mosam kadu")
    private val SCAM_NEGATED = listOf("not safe", "isn't safe", "isnt safe", "don't trust", "dont trust", "do not trust", "सुरक्षित नहीं", "सही नहीं",
        "भरोसा मत", "సురక్షితం కాదు", "నమ్మకండి", "nammakandi",
        "not genuine", "isn't genuine", "isnt genuine", "not fine", "isn't fine", "isnt fine", "not ok", "not okay", "not real",
        "असली नहीं", "ठीक नहीं", "నిజం కాదు")
    /** Words of doubt: with them (or a question mark) a "safe" is not an answer, so no green strip shows. */
    private val DOUBT = listOf("not sure", "unsure", "don't know", "dont know", "do not know", "maybe", "may be", "let me check", "i'll check",
        "pata nahi", "shayad", "पता नहीं", "शायद", "తెలియదు", "ఏమో", "teliyadu")
    private val SCAM = listOf("scam", "fraud", "fake", "spam", "cheat", "dhokha", "dhoka", "farzi", "nakli", "धोखा", "फ्रॉड", "फर्जी", "नकली",
        "మోసం", "ఫేక్", "mosam", "fraud ga")
    private val SAFE = listOf("safe", "genuine", "it's fine", "its fine", "it is fine", "sahi hai", "asli hai", "theek hai", "सही है", "असली है",
        "ठीक है", "सुरक्षित", "నిజమే", "సరైనదే", "సురక్షితం", "nijame")

    private fun norm(s: String) = " " + s.lowercase().replace(Regex("[\\s.,!?;:\"“”'’()।-]+"), " ").trim() + " "

    /** A whole word or phrase of [w] in [t]; an ASCII word of 4 letters or more may also start a longer word ("scammer"). */
    private fun has(t: String, list: List<String>) = list.any { raw ->
        val w = norm(raw).trim()
        if (w.all { it.code < 128 }) t.contains(" $w ") || (w.length >= 4 && !w.contains(' ') && t.contains(" $w")) else t.contains(w)
    }

    /**
     * What the reply plainly says, or null when it says neither. "Not safe" and "not genuine" are scam;
     * "not a scam" is safe; scam wins when both appear; a safe with a question or a doubt is neither.
     */
    fun says(text: String?): Says? {
        val t = norm(text ?: return null)
        if (has(t, SCAM_NEGATED)) return Says.SCAM
        val negated = has(t, SAFE_NEGATED)
        if (!negated && has(t, SCAM)) return Says.SCAM
        // A green "says: safe" only for a plain answer: "Is it safe?" or "not sure it's safe" shows no strip.
        if (negated || has(t, SAFE)) return if ('?' in text || has(t, DOUBT)) null else Says.SAFE
        return null
    }
}
