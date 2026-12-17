package app.bharosa.core

import app.bharosa.core.match.Slots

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
    /** Token index of the first matched word; orders the parts of a compound request. */
    val at: Int = -1,
)

object Matcher {

    // Single words match a whole word (short Roman words) or the start of a
    // word (Indic scripts, and Roman words of 5+ letters), because speech
    // output joins suffixes onto the stem: మోగ matches మోగట్లేదు,
    // cheekati matches cheekatiga. Phrases with a space count double.
    // Generic words such as "not coming" / "nahi aa rahe" / "raavatledu" are
    // left out on purpose, because they fit every complaint and would cause
    // false ties. Generic verbs ("add", "put", "जोड़", "పెట్టు") are left out
    // for the same reason.
    // Hindi and Telugu entries: // needs native check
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
            "చీకటి", "వెలుతురు", "బ్రైట్‌నెస", "స్క్రీన్ ఆఫ", "డిమ్", "cheekati", "veluthuru",
        ),
        RecipeId.TORCH_ON to listOf(
            "torch", "flashlight", "flash light", "light on",
            "टॉर्च", "टार्च", "बत्ती", "torch jala", "light jala",
            "టార్చ", "torch veyyi", "light veyyi",
        ),
        RecipeId.SET_ALARM to listOf(
            "alarm", "wake me", "remind me", "reminder",
            "tablet", "medicine", "pill", "pills",
            "अलार्म", "जगा", "alarm laga", "jagana", "उठा देना", "उठाना", "utha dena", "utha do", "uthana", "याद दिला", "yaad dila", "yaad dilana", "yaad dilao",
            "गोली", "दवा", "दवाई", "goli", "dawai", "davai",
            "అలారం", "అలారమ", "లేపు", "లేపండి", "alarm pettu", "lepu", "lepandi", "గుర్తు చేయ", "గుర్తు చెయ్య", "gurthu cheyyi",
            "gurthu chey", "gurtu cheyyi", "మాత్ర", "మందు", "matra", "mathra", "mandu",
        ),
        RecipeId.VOLUME_UP to listOf(
            "volume", "louder", "can t hear", "cannot hear", "volume up", "increase volume",
            "आवाज़ बढ़ा", "आवाज बढ़ा", "वॉल्यूम", "awaaz badha", "awaz badhao",
            "వాల్యూమ", "గట్టిగా", "volume penchu", "gattiga",
        ),
        RecipeId.CALENDAR_ADD to listOf(
            "doctor", "dentist", "appointment", "calendar", "checkup", "check up",
            "डॉक्टर", "डाक्टर", "अपॉइंटमेंट", "अपॉइन्टमेंट", "अपोइंटमेंट", "कैलेंडर", "कैलेण्डर", "चेकअप",
            "daktar", "doctar",
            "డాక్టర", "అపాయింట్‌మెంట్", "అపాయింట్మెంట్", "క్యాలెండర", "క్యాలండర", "చెకప్",
        ),
        RecipeId.NAVIGATE to listOf(
            "hospital", "route", "way to", "directions", "map", "maps", "take me", "go to", "how to go", "how do i go",
            "अस्पताल", "हॉस्पिटल", "रास्ता", "रास्ते", "ले चलो", "ले चलिए", "कैसे जाऊं", "कैसे जाऊँ", "नक्शा",
            "aspatal", "haspatal", "rasta", "raasta", "le chalo", "kaise jaun", "kaise jau",
            "ఆసుపత్రి", "ఆస్పత్రి", "హాస్పిటల్", "దారి", "ఎలా వెళ్ళాల", "ఎలా వెళ్లాల", "తీసుకెళ్ళ", "తీసుకెళ్ల",
            "మ్యాప్", "daari", "dari", "ela vellali", "teesukellu", "tisukellu",
        ),
    ).mapValues { (_, ws) -> ws.map(::normalize) }

    /** Apps a person may name in an APP_NOTIFICATIONS request. */
    private val appNames: Map<String, String> = mapOf(
        "whatsapp" to "com.whatsapp", "वॉट्सऐप" to "com.whatsapp", "व्हाट्सएप" to "com.whatsapp",
        "వాట్సాప్" to "com.whatsapp", "watsap" to "com.whatsapp",
        "phonepe" to "com.phonepe.app", "फोनपे" to "com.phonepe.app", "ఫోన్‌పే" to "com.phonepe.app",
        "youtube" to "com.google.android.youtube", "यूट्यूब" to "com.google.android.youtube",
        "యూట్యూబ్" to "com.google.android.youtube",
        "telegram" to "org.telegram.messenger",
    )

    /**
     * When two recipes score the same, some pairs still have a clear winner:
     * "turn on the torch, it is dark" names the torch; "remind me of the
     * doctor on Friday" with a day is a calendar entry.
     */
    private fun pairWinner(a: Match, b: Match, norm: String): RecipeId? {
        val pair = setOf(a.recipe, b.recipe)
        return when {
            RecipeId.APP_NOTIFICATIONS in pair && findApp(norm) != null -> RecipeId.APP_NOTIFICATIONS
            pair == setOf(RecipeId.TORCH_ON, RecipeId.SCREEN_DIM) -> RecipeId.TORCH_ON
            pair == setOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD) && Slots.day(norm) != null -> RecipeId.CALENDAR_ADD
            else -> null
        }
    }

    fun normalize(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC)
            .lowercase()
            .replace("\u200C", "").replace("\u200D", "")
            .replace(Regex("[\\p{Punct}।॥]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Every recipe with at least one hit, best first. */
    private fun scoreAll(norm: String): List<Match> {
        val tokens = Slots.tokens(norm)
        return lexicon.map { (id, words) ->
            val hits = words.filter { Slots.indexOf(tokens, it) >= 0 }.distinct()
            var bonus = 0
            if (id == RecipeId.APP_NOTIFICATIONS && findApp(norm) != null) bonus++
            // Slot evidence counts only beside a real keyword, so "Monday" or
            // "8" alone never picks a recipe.
            if (hits.isNotEmpty() && id == RecipeId.CALENDAR_ADD && Slots.day(norm) != null) bonus++
            if (hits.isNotEmpty() && id == RecipeId.SET_ALARM && (Slots.time(norm) ?: Slots.inMinutes(norm)) != null) bonus++
            if (id == RecipeId.CALLS_SILENT && isMakeCall(tokens, hits)) return@map Match(id, 0, emptyList())
            val at = hits.map { Slots.indexOf(tokens, it) }.minOrNull() ?: -1
            Match(id, hits.sumOf { weight(it) } + bonus, hits, at = at)
        }.filter { it.score > 0 }.sortedByDescending { it.score }
    }

    private val callWords = listOf("call", "calls", "कॉल", "కాల్").map(::normalize).toSet()
    private val makeCallVerbs = listOf("karo", "kar", "karna", "kardo", "lagao", "laga", "milao",
        "करो", "कर", "करना", "लगाओ", "लगा", "मिलाओ",
        "చేయి", "చెయ్యి", "చేయండి", "cheyyi", "chey", "cheyi", "cheyandi", "kalupu", "కలుపు").map(::normalize).toSet()

    /**
     * "Call my son", "beta ko call karo", "అబ్బాయికి కాల్ చేయి" ask to make a
     * call, which no recipe does; they must not start the ringer check. Only
     * when "call" is the sole ringer word heard: "call vaste mogatledu" is
     * still a complaint. // needs native check
     */
    private fun isMakeCall(tokens: List<String>, hits: List<String>): Boolean {
        if (hits.isEmpty() || !hits.all { it in callWords }) return false
        if (tokens.firstOrNull() in callWords) return true
        return tokens.indices.any { i -> tokens[i] in callWords && tokens.getOrNull(i + 1) in makeCallVerbs }
    }

    /**
     * Returns the single best recipe, or null when nothing matched or two
     * recipes tie, in which case the app shows the big-button list.
     */
    fun match(text: String): Match? {
        val norm = " " + normalize(text) + " "
        val scored = scoreAll(norm)
        if (scored.isEmpty()) return null
        if (scored.size > 1 && scored[0].score == scored[1].score) {
            // A three-way tie is never broken.
            if (scored.size > 2 && scored[2].score == scored[0].score) return null
            val w = pairWinner(scored[0], scored[1], norm) ?: return null
            return withSlots(scored.first { it.recipe == w }, norm)
        }
        return withSlots(scored[0], norm)
    }

    // ---- compound requests ---------------------------------------------

    // Words that join two requests. "కూడా" (also) is left out: it follows the
    // object ("doctor kooda"), so splitting there would cut a request in half.
    private val joiners = listOf(
        "and", "also", "then", "plus", "और", "तथा", "फिर", "साथ ही", "aur", "or", "phir", "fir",
        "మరియు", "ఇంకా", "తర్వాత", "తరువాత", "mariyu", "inka", "tarvata", "taruvata",
    ).map(::normalize)

    /**
     * Splits what was heard into clauses at commas, full stops, danda and
     * joining words ("and", "और", "aur", "మరియు", "inka"). Returns one
     * normalized string per clause; a sentence with no joiner gives one.
     */
    fun clauses(text: String): List<String> {
        val parts = text.split(Regex("[,;।॥\\n]|\\.(\\s|$)"))
        val out = mutableListOf<String>()
        for (p in parts) {
            val tokens = Slots.tokens(normalize(p))
            var cur = mutableListOf<String>()
            var i = 0
            while (i < tokens.size) {
                val j = joiners.firstOrNull { w ->
                    val ws = w.split(' ')
                    i + ws.size <= tokens.size && tokens.subList(i, i + ws.size) == ws
                }
                if (j != null) {
                    if (cur.isNotEmpty()) out += cur.joinToString(" ")
                    cur = mutableListOf(); i += j.split(' ').size
                } else { cur += tokens[i]; i++ }
            }
            if (cur.isNotEmpty()) out += cur.joinToString(" ")
        }
        return out
    }

    /**
     * Every request in one sentence, in the order spoken: "Remind me to take
     * my BP tablet at 8 every night and add my eye doctor on Friday" gives
     * SET_ALARM (20:00, daily) then CALENDAR_ADD (FRIDAY, "eye doctor").
     *
     * 1. Split at joiners and commas; if two or more clauses give different
     *    requests and at least one is a Do, return them (see [combine]): the
     *    Do requests in spoken order, then any Fix ("turn off dnd and set
     *    alarm at 8" gives SET_ALARM then CALLS_SILENT). A Fix runs last
     *    because it may leave a Settings page open. Fixes alone are not
     *    combined: the sentence is matched as a whole, as before.
     * 2. Otherwise (speech engines give no commas, and Telugu often has no
     *    joiner; a Fix is never added here) look for two Do recipes in the whole sentence that each have
     *    a score of 2 or more and their own slot (alarm: an hour; calendar:
     *    a day). Slots are given by type: the time and "daily" to the alarm,
     *    the day and title to the calendar.
     * 3. Otherwise return match(text) alone (or nothing).
     * match() is unchanged by this.
     */
    fun matchAll(text: String): List<Match> {
        val pieces = clauses(text)
        if (pieces.size > 1) {
            val found = combine(pieces.mapNotNull { match(it) }, { it.recipe }, { it.recipe to it.slots })
            if (found.size >= 2) return found
        }
        val norm = " " + normalize(text) + " "
        val anchored = scoreAll(norm).filter { it.recipe.kind == RecipeId.Kind.DO && it.score >= 2 }
            .filter {
                when (it.recipe) {
                    RecipeId.SET_ALARM -> Slots.time(norm) != null
                    RecipeId.CALENDAR_ADD -> Slots.day(norm) != null
                    else -> true
                }
            }
        if (anchored.size >= 2) {
            val ids = anchored.map { it.recipe }.toSet()
            return anchored.sortedBy { it.at }.map { withSlots(it, norm, ids) }
        }
        return listOfNotNull(match(text))
    }

    /**
     * The rule for clause-by-clause results, shared with Ladder: Do parts in
     * spoken order (two the same with the same slots count once), then each
     * Fix once, and only when there is a Do beside it. A Fix that only
     * explains a Do ("turn on the torch, it is dark": SCREEN_DIM beside
     * TORCH_ON) is dropped.
     */
    fun <T> combine(parts: List<T>, id: (T) -> RecipeId, key: (T) -> Any): List<T> {
        val dos = parts.filter { id(it).kind == RecipeId.Kind.DO }.distinctBy(key)
        if (dos.isEmpty()) return emptyList()
        val doIds = dos.map(id).toSet()
        val fixes = parts.filter { id(it).kind == RecipeId.Kind.FIX }.distinctBy(id)
            .filterNot { f -> explains[id(f)]?.let { it in doIds } == true }
        return dos + fixes
    }

    /** A Fix that, said beside this Do, is the reason for the Do rather than a second request. */
    private val explains = mapOf(RecipeId.SCREEN_DIM to RecipeId.TORCH_ON)

    // ---- slots ----------------------------------------------------------

    /**
     * `others` are the other recipes heard in the same sentence; a slot that
     * belongs to one of them (the alarm's time) is not given to this one.
     */
    private fun withSlots(m: Match, norm: String, others: Set<RecipeId> = emptySet()): Match {
        val slots = linkedMapOf<String, String>()
        fun put(h: Int, min: Int) { slots["hour"] = h.toString(); slots["minute"] = min.toString() }
        fun time() = Slots.time(norm)?.let { (h, min) -> put(h, min) }
        // An alarm and a calendar entry in one sentence, each with its own
        // clock time: each takes the time nearest its own keywords.
        val shared = setOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD)
        val split = m.recipe in shared && others.containsAll(shared) && Slots.times(norm).size >= 2
        when (m.recipe) {
            RecipeId.APP_NOTIFICATIONS -> findApp(norm)?.let { slots["package"] = it }
            RecipeId.SET_ALARM -> {
                if (split) ownTime(RecipeId.SET_ALARM, norm)?.let { put(it.hour, it.minute) } else time()
                // "in 10 minutes": no clock hour; the alarm recipe asks for the time until it reads inMinutes.
                if ("hour" !in slots) Slots.inMinutes(norm)?.let { slots["inMinutes"] = it.toString() }
                Slots.repeat(norm)?.let { slots["repeat"] = it }
                Slots.label(norm)?.let { slots["label"] = it }
            }
            RecipeId.CALENDAR_ADD -> {
                (Slots.day(norm) ?: Slots.relativeDay(norm))?.let { slots["day"] = it }
                Slots.title(norm)?.let { slots["title"] = it }
                when {
                    split -> ownTime(RecipeId.CALENDAR_ADD, norm)?.let { put(it.hour, it.minute) }
                    RecipeId.SET_ALARM !in others -> time()
                }
            }
            RecipeId.NAVIGATE -> slots["destination"] = Slots.destination(norm)
            else -> Unit
        }
        return m.copy(slots = slots)
    }

    /** Token positions of every keyword of [id] heard in [norm]. */
    private fun keywordAt(id: RecipeId, norm: String): List<Int> {
        val t = Slots.tokens(norm)
        return lexicon.getValue(id).map { Slots.indexOf(t, it) }.filter { it >= 0 }
    }

    /**
     * Two clock times, an alarm and a calendar entry: the pair of times that
     * sits nearest both sets of keywords in all wins ("friday doctor at 10 am
     * alarm at 6 pm": the alarm is 18:00, the doctor 10:00). On a tie the
     * alarm takes the time spoken first.
     */
    private fun ownTime(id: RecipeId, norm: String): Slots.ClockTime? {
        val times = Slots.times(norm)
        fun dist(r: RecipeId, tm: Slots.ClockTime): Int =
            keywordAt(r, norm).minOfOrNull { kotlin.math.abs(it - tm.at) } ?: 1000
        val best = times.flatMap { a -> times.filter { it !== a }.map { c -> a to c } }
            .minByOrNull { (a, c) -> dist(RecipeId.SET_ALARM, a) + dist(RecipeId.CALENDAR_ADD, c) }
            ?: return null
        return if (id == RecipeId.SET_ALARM) best.first else best.second
    }

    private fun findApp(norm: String): String? =
        appNames.entries.firstOrNull { contains(norm, it.key) }?.value

    /** Longer phrases count more than single words. */
    private fun weight(word: String): Int = if (word.contains(' ')) 2 else 1

    internal fun contains(norm: String, word: String): Boolean {
        val w = normalize(word)
        if (w.isEmpty()) return false
        return Slots.indexOf(Slots.tokens(norm), w) >= 0
    }

    /** See Slots.time. Kept here because callers already use it. */
    fun parseTime(norm: String): Pair<Int, Int>? = Slots.time(normalize(norm))
}

/** The spoken yes that every risky step waits for. */
object Confirm {
    // Polite Telugu forms (-ండి) and Hindi "जी" forms are listed whole,
    // because matching is by whole token. // needs native check
    private val yes = listOf(
        "yes", "ok", "okay", "do it", "go ahead",
        "हाँ", "हां", "हा", "ठीक", "करो", "कर दो", "हाँ जी", "जी हाँ",
        "haan", "han", "ha", "theek", "karo", "kar do", "haan ji", "ji haan",
        "అవును", "అవునండి", "సరే", "సరేనండి", "సరేనండీ", "చేయి", "చేయండి", "చెయ్యండి",
        "avunu", "avunandi", "sare", "sarenandi", "cheyyi", "chey", "cheyandi", "cheyyandi",
        // Common polite forms (tester round 3). Still NO beside a negation and
        // UNCLEAR beside a question back, because those are checked first. // needs native check
        "yeah", "yep", "sure", "ओके", "ఓకే", "thik", "haanji", "hanji", "हाँजी", "हांजी",
        "kar dijiye", "kar dijie", "कर दीजिए", "कर दीजिये", "అలాగే", "alage", "alaage",
        "చేసేయండి", "చేసేయి", "cheseyandi", "cheseyi",
    )

    /**
     * Words that ask the question back: "haan? kya?", "yes? what?",
     * "avunu emi", "ok what did you say". Speech engines drop the "?", so a
     * yes word beside one of these is a "pardon?", not a yes: UNCLEAR, asked
     * again (review B7). // needs native check
     */
    private val askBack = listOf(
        "what", "sorry", "pardon", "repeat", "again", "huh", "say again", "come again",
        "kya", "क्या", "kya bola", "क्या बोला", "kya kaha", "क्या कहा", "phir se", "फिर से", "fir se",
        "dobara", "दोबारा",
        "emi", "ఏమి", "emiti", "ఏమిటి", "enti", "ఏంటి", "em", "ఏం", "malli", "మళ్ళీ", "మళ్లీ",
        "malli cheppu", "మళ్ళీ చెప్పు",
    )

    /** Hindi "na"/"ना" before a verb is "don't": "na karo", "ऐसा ना करो". After the verb it is a polite tag ("haan karo na"). */
    private val naWords = listOf("na", "ना").map(Matcher::normalize).toSet()

    internal val hindiVerbs = listOf(
        "karo", "kar", "karna", "karein", "karen", "kariye", "kijiye", "kijie", "kardo", "karde",
        "करो", "कर", "करना", "करें", "करिए", "करिये", "कीजिए", "कीजिये",
    ).map(Matcher::normalize).toSet()

    /**
     * Any of these makes the answer NO, even beside a yes word: a negation
     * ("not", "never", "नहीं", "కాదు"), a refusal ("cancel", "मत", "వద్దు"),
     * or a deferral ("later", "बाद में", "తర్వాత"), because "do not do it",
     * "haan nahin" and "ok, not now" all mean: do nothing yet.
     * Roman Hindi "na" is left out on purpose: "haan karo na" is a yes.
     * Reading too much as NO is the safe side: the step simply does not run.
     */
    private val no = listOf(
        // English
        "no", "nope", "nah", "not", "never", "stop", "don't", "dont", "do not", "cancel", "wait",
        "hold on", "later", "leave it", "never mind", "nevermind",
        // Hindi, Devanagari
        "नहीं", "नही", "नहि", "नहिं", "मत", "रुको", "रुकिए", "रुकिये", "बाद में", "बाद", "रहने दो",
        "छोड़ो", "छोड़ दो", "कैंसल",
        // Hindi, Roman
        "nahi", "nahin", "nahee", "nahii", "nai", "nhi", "mat", "ruko", "rukiye", "rukie",
        "baad", "baad mein", "baad me", "rehne do", "rahne do", "chhodo", "chodo",
        // Telugu, script
        "వద్దు", "వద్దండి", "వద్దండీ", "కాదు", "కాదండి", "ఆగు", "ఆగండి", "ఆపు", "ఆపండి",
        "చేయకు", "చేయకండి", "చెయ్యకు", "చెయ్యకండి", "చేయొద్దు", "చెయ్యొద్దు", "చేయవద్దు",
        "తర్వాత", "తరువాత", "ఇప్పుడు కాదు",
        // Telugu, Roman
        "vaddu", "vaddandi", "voddu", "oddu", "kaadu", "kadu", "kaadandi", "aagu", "agu", "aagandi", "aapu",
        "cheyaku", "cheyyaku", "cheyakandi", "cheyyoddu", "tarvata", "tarvatha", "taruvata", "taruvatha",
    )

    /**
     * Telugu joins "don't" onto the verb: పెట్టొద్దు, చేయవద్దు, pettoddu,
     * cheyyavaddu. A word ending in one of these is a NO whatever the verb.
     * // needs native check
     */
    internal val noEndings = listOf(
        "ొద్దు", "ొద్దండి", "ొద్దండీ", "వద్దు", "వద్దండి", "వద్దండీ",
        "oddu", "oddandi", "vaddu", "vaddandi", "voddu",
    ).map(Matcher::normalize)

    /** Short syllables that, said twice or more in a row, are laughter. // needs native check */
    private val laughSyllables = listOf("ha", "he", "hi", "हा", "ही", "హ", "హా").map(Matcher::normalize).toSet()
    private val laughWord = Regex("^(?:(?:ha|he|hi){2,}h?|(?:हा|ही){2,}|(?:హ|హా){2,})$")

    /** "ha ha", "haha", "हाहा", "హహహ": laughter, not a yes, even though "ha" alone is one. */
    private fun laughing(tokens: List<String>): Boolean =
        tokens.any { laughWord.matches(it) } ||
            tokens.zipWithNext().any { (a, b) -> a in laughSyllables && b in laughSyllables }

    enum class Answer { YES, NO, UNCLEAR }

    /**
     * "No" wins over "yes" when both are heard, so a muddled answer never acts.
     * Laughter is UNCLEAR (asked again), never YES.
     */
    fun read(text: String): Answer {
        val norm = " " + Matcher.normalize(text) + " "
        // Whole words only, in every script: a short yes such as "हा" must
        // not match inside a longer word, and "not" must not match "noted".
        val tokens = norm.trim().split(' ').filter { it.isNotEmpty() }
        fun hit(words: List<String>) = words.any { w ->
            val n = Matcher.normalize(w)
            if (n.contains(' ')) norm.contains(" $n ") else tokens.any { it == n }
        }
        val naBeforeVerb = tokens.zipWithNext().any { (a, b) -> a in naWords && b in hindiVerbs }
        return when {
            hit(no) || naBeforeVerb || tokens.any { t -> noEndings.any { t.endsWith(it) } } -> Answer.NO
            laughing(tokens) -> Answer.UNCLEAR
            hit(askBack) -> Answer.UNCLEAR
            hit(yes) -> Answer.YES
            else -> Answer.UNCLEAR
        }
    }
}
