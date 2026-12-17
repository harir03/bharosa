package app.bharosa.core

/**
 * Step 3 of the fallback ladder in stack.md: a keyword matcher with no model.
 * It turns what the person said into one recipe id, or null when it cannot
 * tell. It never guesses between two recipes that score the same.
 *
 * Words are listed in English, Hindi (Devanagari and Roman) and Telugu
 * (Telugu script and Roman), because speech engines return either script.
 */
enum class RecipeId(val kind: Kind) {
    // Fix: repair the phone itself
    CALLS_SILENT(Kind.FIX),        // Do Not Disturb, silent or ring volume 0
    APP_NOTIFICATIONS(Kind.FIX),   // "WhatsApp messages aren't coming"
    DATA_SAVER(Kind.FIX),
    TEXT_TOO_SMALL(Kind.FIX),
    SCREEN_DIM(Kind.FIX),

    // Do: an everyday task
    TORCH_ON(Kind.DO),
    SET_ALARM(Kind.DO),            // also the daily medicine alarm (slot repeat=daily)
    VOLUME_UP(Kind.DO),
    CALENDAR_ADD(Kind.DO),         // "add my eye doctor on Friday"
    NAVIGATE(Kind.DO);             // "route to the hospital"

    enum class Kind { FIX, DO }
}

data class Match(
    val recipe: RecipeId,
    val score: Int,
    val matched: List<String>,
    val slots: Map<String, String> = emptyMap(),
)

object Matcher {

    // Single words match a whole word (Roman) or the start of a word (Indic
    // scripts, whose speech output joins suffixes onto the stem: మోగ matches
    // మోగట్లేదు). Phrases with a space count double. Generic words such as
    // "not coming" / "nahi aa rahe" / "raavatledu" are left out on purpose,
    // because they fit every complaint and would cause false ties.
    private val lexicon: Map<RecipeId, List<String>> = mapOf(
        RecipeId.CALLS_SILENT to listOf(
            "call", "calls", "ring", "ringing", "ringtone", "silent", "do not disturb", "dnd", "not ringing",
            "कॉल", "घंटी", "बजता", "बजती", "बज रह", "साइलेंट", "ghanti", "bajta", "bajti", "baj rahi", "baj raha",
            "కాల్", "మోగ", "సైలెంట్", "రింగ్", "mogadam", "mogatledu", "mogaledu", "ring avvatledu",
        ),
        RecipeId.APP_NOTIFICATIONS to listOf(
            "message", "messages", "notification", "notifications", "chat",
            "मैसेज", "मेसेज", "नोटिफिकेशन", "messege", "msg",
            "మెసేజ", "నోటిఫికేషన", "message lu", "messages raavatledu",
        ),
        RecipeId.DATA_SAVER to listOf(
            "data saver", "internet", "data", "net", "mobile data",
            "डेटा", "डाटा", "इंटरनेट", "नेट",
            "డేటా", "ఇంటర్నెట", "నెట",
        ),
        RecipeId.TEXT_TOO_SMALL to listOf(
            "font", "text small", "letters small", "small letters", "can t read", "cannot read", "bigger text", "text bigger",
            "अक्षर", "छोटे", "छोटा", "पढ़", "akshar", "chhote", "chote", "padh nahi",
            "అక్షర", "చిన్నగ", "చదవ", "aksharalu", "chinnaga", "chadavaleka",
        ),
        RecipeId.SCREEN_DIM to listOf(
            "dim", "dark", "brightness", "screen off", "screen goes off", "screen dark",
            "अंधेरा", "धुंधला", "रोशनी", "स्क्रीन बंद", "roshni", "andhera", "screen band",
            "చీకటి", "వెలుతురు", "బ్రైట్‌నెస", "స్క్రీన్ ఆఫ", "cheekati", "veluthuru",
        ),
        RecipeId.TORCH_ON to listOf(
            "torch", "flashlight", "flash light", "light on",
            "टॉर्च", "टार्च", "बत्ती", "torch jala", "light jala",
            "టార్చ", "torch veyyi", "light veyyi",
        ),
        RecipeId.SET_ALARM to listOf(
            "alarm", "wake me",
            "अलार्म", "जगा", "alarm laga", "jagana",
            "అలారం", "అలారమ", "లేపు", "alarm pettu", "lepu",
        ),
        RecipeId.VOLUME_UP to listOf(
            "volume", "louder", "can t hear", "cannot hear", "volume up", "increase volume",
            "आवाज़ बढ़ा", "आवाज बढ़ा", "वॉल्यूम", "awaaz badha", "awaz badhao",
            "వాల్యూమ", "గట్టిగా", "volume penchu", "gattiga",
        ),
    )

    /** Apps a person may name in an APP_NOTIFICATIONS request. */
    private val appNames: Map<String, String> = mapOf(
        "whatsapp" to "com.whatsapp", "वॉट्सऐप" to "com.whatsapp", "व्हाट्सएप" to "com.whatsapp",
        "వాట్సాప్" to "com.whatsapp", "watsap" to "com.whatsapp",
        "phonepe" to "com.phonepe.app", "फोनपे" to "com.phonepe.app", "ఫోన్‌పే" to "com.phonepe.app",
        "youtube" to "com.google.android.youtube", "यूट्यूब" to "com.google.android.youtube",
        "యూట్యూబ్" to "com.google.android.youtube",
        "telegram" to "org.telegram.messenger",
    )

    fun normalize(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC)
            .lowercase()
            .replace("\u200C", "").replace("\u200D", "")
            .replace(Regex("[\\p{Punct}।॥]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Returns the single best recipe, or null when nothing matched or two
     * recipes tie, in which case the app shows the big-button list.
     */
    fun match(text: String): Match? {
        val norm = " " + normalize(text) + " "
        val scored = lexicon.map { (id, words) ->
            val hits = words.filter { contains(norm, it) }.distinct()
            val bonus = if (id == RecipeId.APP_NOTIFICATIONS && findApp(norm) != null) 1 else 0
            Match(id, hits.sumOf { weight(it) } + bonus, hits)
        }.filter { it.score > 0 }.sortedByDescending { it.score }

        if (scored.isEmpty()) return null
        if (scored.size > 1 && scored[0].score == scored[1].score) {
            return tieBreak(scored[0], scored[1], norm)
        }
        return withSlots(scored[0], norm)
    }

    /** A named app means the person is talking about that app's messages. */
    private fun tieBreak(a: Match, b: Match, norm: String): Match? {
        val pair = setOf(a.recipe, b.recipe)
        if (RecipeId.APP_NOTIFICATIONS in pair && findApp(norm) != null) {
            val m = if (a.recipe == RecipeId.APP_NOTIFICATIONS) a else b
            return withSlots(m, norm)
        }
        return null
    }

    private fun withSlots(m: Match, norm: String): Match {
        val slots = mutableMapOf<String, String>()
        when (m.recipe) {
            RecipeId.APP_NOTIFICATIONS -> findApp(norm)?.let { slots["package"] = it }
            RecipeId.SET_ALARM -> parseTime(norm)?.let { (h, min) ->
                slots["hour"] = h.toString(); slots["minute"] = min.toString()
            }
            else -> Unit
        }
        return m.copy(slots = slots)
    }

    private fun findApp(norm: String): String? =
        appNames.entries.firstOrNull { contains(norm, it.key) }?.value

    /** Longer phrases count more than single words. */
    private fun weight(word: String): Int = if (word.contains(' ')) 2 else 1

    internal fun contains(norm: String, word: String): Boolean {
        val w = normalize(word)
        if (w.isEmpty()) return false
        val ascii = w.all { it.code < 128 }
        return if (w.contains(' ')) {
            if (ascii) norm.contains(" $w ") else norm.contains(" $w")
        } else {
            val tokens = norm.split(' ')
            if (ascii) tokens.any { it == w } else tokens.any { it.startsWith(w) }
        }
    }

    /**
     * Reads a time such as "7", "7:30", "7 30", "7 baje", "subah 6",
     * "ఉదయం 6", "शाम 7". Evening words add 12 hours. Returns null when
     * there is no hour, and the alarm recipe then asks for it.
     */
    fun parseTime(norm: String): Pair<Int, Int>? {
        val m = Regex("(\\d{1,2})(?:[: ](\\d{2}))?").find(norm) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        if (hour > 23 || minute > 59) return null
        val evening = listOf("pm", "evening", "night", "शाम", "रात", "sham", "raat", "సాయంత్రం", "రాత్రి", "sayantram", "ratri")
        if (hour in 1..11 && evening.any { contains(" $norm ", it) }) hour += 12
        if (hour == 12 && listOf("am", "midnight").any { contains(" $norm ", it) }) hour = 0
        return hour to minute
    }
}

/** The spoken yes that every risky step waits for. */
object Confirm {
    private val yes = listOf(
        "yes", "ok", "okay", "do it", "go ahead",
        "हाँ", "हां", "हा", "ठीक", "करो", "haan", "han", "ha", "theek", "karo",
        "అవును", "సరే", "చేయి", "avunu", "sare", "cheyyi", "chey",
    )
    private val no = listOf(
        "no", "stop", "don't", "dont", "cancel", "wait",
        "नहीं", "मत", "रुको", "nahi", "mat", "ruko",
        "వద్దు", "కాదు", "ఆగు", "vaddu", "kaadu", "aagu",
    )

    enum class Answer { YES, NO, UNCLEAR }

    /** "No" wins over "yes" when both are heard, so a muddled answer never acts. */
    fun read(text: String): Answer {
        val norm = " " + Matcher.normalize(text) + " "
        // Whole words only, in every script: a short yes such as "हा" must
        // not match inside a longer word.
        val tokens = norm.trim().split(' ')
        fun hit(words: List<String>) = words.any { w ->
            val n = Matcher.normalize(w)
            if (n.contains(' ')) norm.contains(" $n ") else tokens.any { it == n }
        }
        return when {
            hit(no) -> Answer.NO
            hit(yes) -> Answer.YES
            else -> Answer.UNCLEAR
        }
    }
}
