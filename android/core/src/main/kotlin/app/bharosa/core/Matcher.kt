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
    MESSAGES_LATE(Kind.FIX),       // "messages come late": the app's battery limit
    DATA_SAVER(Kind.FIX),
    TEXT_TOO_SMALL(Kind.FIX),
    SCREEN_DIM(Kind.FIX),
    PHONE_FULL(Kind.FIX),          // "phone is full": old videos to the bin, after two yeses

    // Do: an everyday task
    TORCH_ON(Kind.DO),
    SET_ALARM(Kind.DO),            // also the daily medicine alarm (slot repeat=daily)
    VOLUME_UP(Kind.DO),
    CALENDAR_ADD(Kind.DO),         // "add my eye doctor on Friday"
    NAVIGATE(Kind.DO),             // "route to the hospital"

    // Added 20 Dec (remake/fixes). Words, slots and tie rules: core/match/MoreWords.kt.
    BLUETOOTH_AUDIO(Kind.FIX),     // "earphones aren't connecting": Bluetooth off or the earphones not connected
    WIFI_OFF(Kind.FIX),            // "Wi-Fi isn't working": Wi-Fi off, not connected, or no internet on it
    MIC_BLOCKED(Kind.FIX),         // "they can't hear me on WhatsApp": the app's mic permission or Android's mic switch
    CAMERA_BLOCKED(Kind.FIX),      // "the camera is black in WhatsApp": the app's camera permission or Android's camera switch
    ROTATE_STUCK(Kind.FIX),        // "the screen doesn't turn": auto-rotate off (or on, when it keeps turning)
    KEYBOARD_LANGUAGE(Kind.FIX),   // "the keyboard is in the wrong language"
    TIMER(Kind.DO),                // "timer for 10 minutes"
    REMINDER(Kind.DO),             // "remind me to pay the electricity bill tomorrow at 5"
    OPEN_APP(Kind.DO),             // "open WhatsApp" (payment and bank apps are only opened)
    CALL_FAMILY(Kind.DO),          // "call my son": the dialer opens with the number; the person presses call
    CALENDAR_TODAY(Kind.DO);       // "what is on my calendar today?"

    enum class Kind { FIX, DO }
}

/**
 * What [Matcher.read] heard in one sentence: the requests to run, and the
 * recipes the person asked NOT to do ("don't turn on the torch", "torch mat
 * jalao", "torch vaddu"). When [matches] is empty and [refused] is not
 * ([allRefused]), the flow should say "Okay, I won't" and change nothing,
 * not show the big-button list.
 */
data class Reading(val matches: List<Match>, val refused: List<RecipeId>) {
    val allRefused: Boolean get() = matches.isEmpty() && refused.isNotEmpty()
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
    private val lexicon: Map<RecipeId, List<String>> = (mapOf(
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
        // Only words for late or delayed: "messages" alone stays APP_NOTIFICATIONS.
        RecipeId.MESSAGES_LATE to listOf(
            "late", "come late", "coming late", "delayed", "delay", "only when i open", "when i open",
            "देर से", "देरी", "लेट", "der se", "deri", "late aate", "late aa rahe", "खोलने पर", "kholne par",
            "ఆలస్య", "లేట్", "aalasyam", "alasyam", "late ga", "late avutunnayi", "తెరిస్తేనే", "teriste ne",
        ),
        RecipeId.DATA_SAVER to listOf(
            "data saver", "internet", "data", "net", "mobile data",
            "डेटा", "डाटा", "इंटरनेट", "नेट",
            "డేటా", "ఇంటర్నెట", "నెట",
        ),
        RecipeId.TEXT_TOO_SMALL to listOf(
            "font", "text small", "letters small", "small letters", "can t read", "cannot read", "bigger text", "text bigger",
            // "text is too small", "letters too small": a word between breaks the phrases above.
            "too small", "letters", "bigger",
            "अक्षर", "छोटे", "छोटा", "पढ़", "akshar", "chhote", "chote", "padh nahi",
            "అక్షర", "చిన్నగ", "చదవ", "aksharalu", "chinnaga", "chadavaleka",
        ),
        RecipeId.SCREEN_DIM to listOf(
            "dim", "dark", "brightness", "screen off", "screen goes off", "screen dark",
            "अंधेरा", "धुंधला", "रोशनी", "स्क्रीन बंद", "roshni", "andhera", "screen band",
            "చీకటి", "వెలుతురు", "బ్రైట్‌నెస", "స్క్రీన్ ఆఫ", "డిమ్", "cheekati", "veluthuru",
        ),
        RecipeId.PHONE_FULL to listOf(
            "storage", "phone full", "phone is full", "memory full", "no space", "space full", "not enough space", "out of space",
            "storage full", "old videos", "delete videos",
            "स्टोरेज", "मेमोरी", "जगह नहीं", "फ़ोन भर", "फोन भर", "भर गया", "storage full", "memory full", "jagah nahi", "bhar gaya",
            "స్టోరేజ", "మెమరీ", "స్పేస్", "నిండిపోయ", "ఖాళీ లేదు", "nindipoyindi", "space ledu", "memory nindi",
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
    ) + app.bharosa.core.match.MoreWords.lexicon).mapValues { (_, ws) -> ws.map(::normalize) }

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
            // "WhatsApp messages come late": the late words decide it.
            pair == setOf(RecipeId.APP_NOTIFICATIONS, RecipeId.MESSAGES_LATE) -> RecipeId.MESSAGES_LATE
            RecipeId.APP_NOTIFICATIONS in pair && findApp(norm) != null -> RecipeId.APP_NOTIFICATIONS
            pair == setOf(RecipeId.TORCH_ON, RecipeId.SCREEN_DIM) -> RecipeId.TORCH_ON
            pair == setOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD) && Slots.day(norm) != null -> RecipeId.CALENDAR_ADD
            else -> app.bharosa.core.match.MoreWords.pairWinner(pair, norm)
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
            if (hits.isNotEmpty() && id == RecipeId.MESSAGES_LATE && findApp(norm) != null) bonus++
            // Slot evidence counts only beside a real keyword, so "Monday" or
            // "8" alone never picks a recipe.
            if (hits.isNotEmpty() && id == RecipeId.CALENDAR_ADD && Slots.day(norm) != null) bonus++
            if (hits.isNotEmpty() && id == RecipeId.SET_ALARM && (Slots.time(norm) ?: Slots.inMinutes(norm)) != null) bonus++
            if (id == RecipeId.CALLS_SILENT && isMakeCall(tokens, hits)) return@map Match(id, 0, emptyList())
            val at = hits.map { Slots.indexOf(tokens, it) }.minOrNull() ?: -1
            Match(id, hits.sumOf { weight(it) } + bonus, hits, at = at)
        }.map { app.bharosa.core.match.MoreWords.adjust(it, norm, tokens) }.filter { it.score > 0 }.sortedByDescending { it.score }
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
        val m = rawMatch(norm) ?: return null
        return if (verdict(m, norm) == Verdict.KEEP) m else null
    }

    /** True when the person only said what NOT to do: say "Okay, I won't", change nothing. */
    fun refused(text: String): Boolean = read(text).allRefused

    /** [match] before refusals, opposites and undo are taken out. */
    private fun rawMatch(norm: String): Match? {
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
     * Refused, opposite and undo clauses are taken out first; see [read].
     */
    fun matchAll(text: String): List<Match> = read(text).matches

    /**
     * [matchAll] with the refused recipes kept apart (review B6). Each clause
     * is judged on its own ([verdict]):
     * - a refusal ("don't turn on", "mat jalao", "vaddu", "nahi chahiye")
     *   drops that clause's request and lists it in [Reading.refused];
     * - the opposite direction ("volume down", "torch off", "cancel the
     *   alarm") or an undo ("undo the alarm", "put the volume back") drops it
     *   with no note: no recipe does that, so the big-button list or the
     *   flow's undo words take it;
     * - a short clause that is only a "no" ("torch on karo, nahi nahi")
     *   takes back the clause just before it.
     * When any clause was dropped, the sentence is not matched again as a
     * whole, so a dropped request never comes back by another route.
     */
    fun read(text: String): Reading {
        val r = readClauses(text)
        // Review N7: a recipe refused anywhere in the sentence is not run, even if another clause asked for it.
        return if (r.refused.isEmpty()) r else Reading(r.matches.filter { it.recipe !in r.refused }, r.refused)
    }

    private fun readClauses(text: String): Reading {
        val pieces = clauses(text)
        val refused = mutableListOf<RecipeId>()
        var dropped = false
        val kept = mutableListOf<Pair<String, Match>>()
        var lastKept = false
        for (p in pieces) {
            val norm = " $p "
            val m = rawMatch(norm)
            if (m == null) {
                if (lastKept && Slots.tokens(p).all { it in takeBack }) {
                    refused += kept.removeAt(kept.lastIndex).second.recipe; dropped = true
                }
                lastKept = false
                continue
            }
            lastKept = false
            when (verdict(m, norm)) {
                Verdict.KEEP -> { kept += p to m; lastKept = true }
                Verdict.REFUSED -> { refused += m.recipe; dropped = true }
                Verdict.OTHER -> dropped = true
            }
        }
        if (dropped) {
            val ms = kept.map { it.second }
            if (ms.any { it.recipe.kind == RecipeId.Kind.DO }) return Reading(combine(ms, { it.recipe }, { it.recipe to it.slots }), refused)
            if (kept.isEmpty()) return Reading(emptyList(), refused)
            // Only Fix clauses are left: match what is left as one sentence, as
            // before. A Fix that only explained a refused Do goes too.
            val rest = match(kept.joinToString(" ") { it.first })
                ?.takeUnless { r -> explains[r.recipe]?.let { it in refused } == true }
            return Reading(listOfNotNull(rest), refused)
        }
        if (pieces.size > 1) {
            val found = combine(kept.map { it.second }, { it.recipe }, { it.recipe to it.slots })
            if (found.size >= 2) return Reading(found, refused)
        }
        val norm = " " + normalize(text) + " "
        val scored = scoreAll(norm)
        val anchored = scored.filter { it.recipe.kind == RecipeId.Kind.DO && it.score >= 2 }
            .filter {
                when (it.recipe) {
                    RecipeId.SET_ALARM -> Slots.time(norm) != null
                    RecipeId.CALENDAR_ADD -> Slots.day(norm) != null
                    else -> true
                }
            }
            .let { app.bharosa.core.match.MoreWords.sameRequest(it, norm) }
        if (anchored.size >= 2) {
            // Two requests in one clause: each refusal or opposite goes to the
            // request whose words are nearest it.
            val groups = scored.associate { it.recipe to keywordAt(it.recipe, norm) }
            val left = anchored.filter { a ->
                when (judge(a.recipe, setOf(a.recipe), groups, norm)) {
                    Verdict.KEEP -> true
                    Verdict.REFUSED -> { refused += a.recipe; false }
                    Verdict.OTHER -> false
                }
            }
            if (left.size < anchored.size) return Reading(left.sortedBy { it.at }.map { withSlots(it, norm, left.map { l -> l.recipe }.toSet()) }, refused)
            val ids = anchored.map { it.recipe }.toSet()
            return Reading(anchored.sortedBy { it.at }.map { withSlots(it, norm, ids) }, refused)
        }
        val m = rawMatch(norm) ?: return Reading(emptyList(), refused)
        return when (verdict(m, norm)) {
            Verdict.KEEP -> Reading(listOf(m), refused)
            Verdict.REFUSED -> Reading(emptyList(), refused + m.recipe)
            Verdict.OTHER -> Reading(emptyList(), refused)
        }
    }

    // ---- refusals, opposites and undo (review B6) -------------------------

    enum class Verdict { KEEP, REFUSED, OTHER }

    /**
     * Whether the clause [norm] asks for [m] (KEEP), refuses it (REFUSED), or
     * asks for its opposite or its undo (OTHER). Every recipe heard in the
     * clause takes the cues nearest it, so in "set an alarm at 8 don't turn
     * on the torch" the "don't" belongs to the torch, not the alarm. Recipes
     * that tied with [m] (and lost on [pairWinner]) count as [m] itself.
     */
    private fun verdict(m: Match, norm: String): Verdict {
        val scored = scoreAll(norm)
        val own = scored.filter { it.score == m.score }.map { it.recipe }.toSet() + m.recipe
        val groups = scored.associate { it.recipe to keywordAt(it.recipe, norm) }
        return judge(m.recipe, own, groups, norm)
    }

    private fun judge(id: RecipeId, own: Set<RecipeId>, groups: Map<RecipeId, List<Int>>, norm: String): Verdict {
        val t = Slots.tokens(norm)
        // Positions of [id] (with its tie partners) against every other recipe heard.
        val ownAt = own.flatMap { groups[it].orEmpty() }
        val others = groups.filterKeys { it !in own }.values.flatten()
        fun mine(at: Int, dir: Dir): Boolean {
            fun after(ps: List<Int>) = ps.filter { it >= at }.minOfOrNull { it - at }
            fun before(ps: List<Int>) = ps.filter { it <= at }.minOfOrNull { at - it }
            fun nearest(ps: List<Int>) = ps.minOfOrNull { kotlin.math.abs(it - at) }
            val (a, b) = when (dir) {
                Dir.AFTER -> (after(ownAt) to after(others)).takeIf { it.first != null || it.second != null }
                    ?: (before(ownAt) to before(others))
                Dir.BEFORE -> (before(ownAt) to before(others)).takeIf { it.first != null || it.second != null }
                    ?: (after(ownAt) to after(others))
                Dir.NEAREST -> nearest(ownAt) to nearest(others)
            }
            return a != null && (b == null || a <= b)
        }
        if (refusalCues(t, (ownAt + others).toSet()).any { c -> !(c.doOnly && id.kind == RecipeId.Kind.FIX) && mine(c.at, c.dir) }) return Verdict.REFUSED
        if (isUndo(t)) return Verdict.OTHER
        if (oppositeAt(id, t).any { mine(it, Dir.NEAREST) }) return Verdict.OTHER
        return Verdict.KEEP
    }

    /**
     * A clause made only of these words takes back the request just before
     * it: "torch on karo, nahi nahi, rehne do", "set an alarm. no, don't".
     * "not today" is not one: it corrects the day. // needs native check
     */
    private val takeBack = n(listOf("no", "nope", "nah", "not", "don", "t", "dont", "never", "mind", "cancel", "wait",
        "stop", "leave", "it", "please", "sorry", "oh", "actually", "nahi", "nahin", "nhi", "नहीं", "नही", "mat", "मत", "rehne",
        "rahne", "do", "रहने", "दो", "ruko", "रुको", "are", "arre", "अरे", "ji", "जी", "vaddu", "voddu", "vaddandi",
        "వద్దు", "వద్దండి", "aagu", "ఆగు", "అయ్యో", "ayyo"))

    private enum class Dir { AFTER, BEFORE, NEAREST }
    private class Cue(val at: Int, val dir: Dir, val doOnly: Boolean = false)

    private fun n(ws: List<String>) = ws.map(::normalize).toSet()

    /** English verbs that make "don't"/"never" a refusal: "don't turn on", not "calls don't ring". */
    private val actionVerbs = n(listOf("turn", "switch", "set", "put", "increase", "raise", "change", "open", "start",
        "make", "add", "remind", "wake", "show", "take", "navigate", "go", "keep", "do", "touch", "use", "give",
        "play", "fix", "enable", "disable", "want", "need", "bother", "mind", "light", "book", "schedule", "create",
        "call", "dial"))

    /** Refusals said after the thing refused: "torch mat jalao", "torch vaddu", "torch nahi chahiye". // needs native check */
    private val refuseAfter = n(listOf("mat", "मत", "vaddu", "voddu", "vaddandi", "వద్దు", "వద్దండి", "వద్దండీ",
        "akkarledu", "akkaraledu", "అక్కర్లేదు", "అక్కరలేదు",
        "చేయకు", "చెయ్యకు", "వేయకు", "వెయ్యకు", "పెట్టకు", "cheyaku", "cheyyaku", "veyaku", "veyyaku", "pettaku"))
    private val refusePhrases = listOf("nahi chahiye", "nahin chahiye", "नहीं चाहिए", "नही चाहिए",
        "zaroorat nahi", "zarurat nahi", "jarurat nahi", "ज़रूरत नहीं", "जरूरत नहीं", "ज़रूरत नही",
        "rehne do", "rahne do", "रहने दो", "रहने दीजिए", "not needed", "not required", "not necessary",
    ).map { normalize(it).split(' ') }
    private val nahiWords = n(listOf("नहीं", "नही", "nahi", "nahin", "nhi", "nai"))
    private val naWords = n(listOf("na", "ना"))
    /** Telugu "-oddu"/"-vaddu" joined onto the verb: వేయొద్దు, pettoddu. "పొద్దు"/"poddu" (morning) is not one. */
    private val notTeluguNo = n(listOf("పొద్దు", "poddu"))

    /** A Hindi command form: karo, jalao, badhana, kijiye, करो, जलाओ, लगाना. // needs native check */
    private fun hindiCommand(tok: String?): Boolean {
        if (tok == null) return false
        if (tok in Confirm.hindiVerbs) return true
        return if (tok.all { it.code < 128 }) {
            tok.length >= 4 && (tok.endsWith("ao") || tok.endsWith("ana") || tok.endsWith("iye") || tok.endsWith("ie"))
        } else {
            tok.endsWith("ाओ") || tok.endsWith("ाना") || tok.endsWith("िए") || tok.endsWith("िये")
        }
    }

    /** "bhoolna mat", "मत भूलना", "మర్చిపోవద్దు": "don't forget" asks FOR the reminder. // needs native check */
    private val forgetStems = n(listOf("bhool", "bhul", "भूल", "भुल", "మర్చిపో", "మరచిపో", "marchipo", "marachipo"))
    private fun isForget(tok: String?) = tok != null && forgetStems.any { tok.startsWith(it) }

    /** [keywords]: token positions where some recipe's words start ("no torch", "no alarm"). */
    private fun refusalCues(t: List<String>, keywords: Set<Int>): List<Cue> {
        val out = mutableListOf<Cue>()
        for (i in t.indices) {
            if (isForget(t[i]) || isForget(t.getOrNull(i - 1)) || isForget(t.getOrNull(i + 1))) continue
            val next = t.getOrNull(i + 1)
            // English, said before the thing refused.
            val verbAt = when {
                t[i] == "don" && next == "t" -> i + 2
                t[i] == "dont" || t[i] == "never" -> i + 1
                t[i] == "do" && next == "not" -> i + 2
                else -> -1
            }
            if (verbAt >= 0 && t.getOrNull(verbAt) in actionVerbs) out += Cue(i, Dir.AFTER)
            if (t[i] == "no" && next == "need") out += Cue(i, Dir.AFTER)
            // "no torch", "no hospital" refuse a Do. For a Fix, "no internet", "no ring" and
            // "no messages" are how people report the fault (review B9), so it stays a request.
            if (t[i] == "no" && (i + 1) in keywords) out += Cue(i, Dir.AFTER, doOnly = true)
            // Hindi and Telugu, said after the thing refused.
            if (t[i] in refuseAfter) out += Cue(i, Dir.BEFORE)
            if (teluguDont(t[i])) out += Cue(i, Dir.BEFORE)
            if (t[i] !in notTeluguNo && Confirm.noEndings.any { t[i].endsWith(it) && t[i] != it } ) out += Cue(i, Dir.BEFORE)
            if (refusePhrases.any { ph -> i + ph.size <= t.size && t.subList(i, i + ph.size) == ph }) out += Cue(i, Dir.BEFORE)
            // "torch na jalao", "torch nahi jalana": no/not before a command.
            if ((t[i] in naWords || t[i] in nahiWords) && hindiCommand(next)) out += Cue(i, Dir.BEFORE)
            // "alarm lagao aur torch nahi": a bare "nahi" ending the clause refuses a Do.
            // A Fix keeps it: "whatsapp chalta nahi" describes the fault.
            if (t[i] in nahiWords && i == t.lastIndex) out += Cue(i, Dir.BEFORE, doOnly = true)
        }
        // "turn on the torch no wait", "torch on kar do ruko", "volume up no no": recognizers drop
        // the comma, so a clause that ends in take-back words with a hard "no" among them refuses
        // the Do before it. A Fix keeps it ("whatsapp chalta nahi"). // needs native check
        var k = t.size
        while (k > 0 && t[k - 1] in takeBack) k--
        if (k in 1 until t.size && t.subList(k, t.size).any { it in hardNo } && !isForget(t[k - 1]))
            out += Cue(k, Dir.BEFORE, doOnly = true)
        // Short refusals of a Do (review B8): "don't torch", "not the torch", "nahi torch", "skip the torch",
        // "forget the torch", "torch na", "torch chhodo". A Fix keeps them ("calls not ringing"). // needs native check
        for (i in t.indices) {
            val next = if (t.getOrNull(i + 1) == "the") i + 2 else i + 1
            val lead = (t[i] == "don" && t.getOrNull(i + 1) == "t" && (i + 2) in keywords) ||
                (t[i] == "dont" && next in keywords) ||
                ((t[i] == "not" || t[i] in nahiWords || t[i] in skipWords) && next in keywords)
            if (lead) out += Cue(i, Dir.AFTER, doOnly = true)
            // "torch na" (no torch), but not "torch jalao na" (a polite tag after the verb).
            if (t[i] in naWords && i == t.lastIndex && (i - 1) in keywords) out += Cue(i, Dir.BEFORE, doOnly = true)
            if (t[i] in leaveAfter) out += Cue(i, Dir.BEFORE, doOnly = true)
        }
        return out
    }

    private val skipWords = n(listOf("skip", "forget"))
    private val leaveAfter = n(listOf("chhodo", "chodo", "chhod", "chod", "छोड़ो", "छोड़", "chhodiye", "छोड़िए"))

    /** Take-back words that alone mean no; "please", "it", "do" and "oh" do not. */
    private val hardNo = n(listOf("no", "nope", "nah", "not", "don", "dont", "never", "cancel", "wait", "stop", "nahi",
        "nahin", "nhi", "नहीं", "नही", "mat", "मत", "ruko", "रुको", "vaddu", "voddu", "vaddandi", "వద్దు", "వద్దండి",
        "aagu", "ఆగు"))

    /**
     * Telugu's polite "please don't" joined onto the verb (review B8): veyakandi, cheyyakandi,
     * pettakandi, teravakandi, వేయకండి, చేయకండి; and "-aku" after a known verb stem: penchaku,
     * పెంచకు ("-aku" alone is also the dative, అమ్మకు "to mother", so it needs the stem). // needs native check
     */
    private fun teluguDont(tok: String): Boolean =
        (tok.length >= 6 && tok.all { it.code < 128 } && tok.endsWith("kandi")) ||
            (tok.length >= 4 && tok.endsWith("కండి")) ||
            akuStems.any { tok == it + "aku" || tok == it + "కు" }

    private val akuStems = n(listOf("pench", "pett", "vey", "veyy", "chey", "cheyy", "terav", "teruv", "teesukell",
        "tisukell", "aarp", "arp", "పెంచ", "పెట్ట", "వేయ", "వెయ్య", "చేయ", "చెయ్య", "తెరవ", "తీసుకెళ్ల", "తీసుకెళ్ళ"))

    private val pehle = n(listOf("पहले", "pehle", "pahle"))
    private val undoAfter = n(listOf("जैसा", "जैसी", "jaisa", "jaisi"))
    private val backVerbs = n(listOf("put", "change", "set", "turn", "make", "bring"))

    /** "undo the alarm", "put the volume back", "volume pehle jaisa karo". Not "go back home". */
    private fun isUndo(t: List<String>): Boolean =
        t.any { it == "undo" || it == "reverse" } ||
            t.indices.any { i -> t[i] in pehle && t.getOrNull(i + 1) in undoAfter } ||
            t.indices.any { i -> t[i] == "back" && t.subList(0, i).any { it in backVerbs } }

    /**
     * Words that ask for the opposite of a Do: no recipe turns the torch off,
     * lowers the volume or deletes an alarm, so these give no match (the
     * big-button list) instead of the wrong action. // needs native check
     */
    private val opposites: Map<RecipeId, List<String>> = mapOf(
        RecipeId.TORCH_ON to listOf("off", "band", "बंद", "bujha", "बुझा", "stop", "ఆఫ్", "ఆర్ప", "arpu", "arpey",
            "ఆపు", "ఆపేయ", "aapu", "aapey",
            // review B8 // needs native check
            "bandh", "of", "close", "shut", "hatao", "hata", "हटा", "aarpu", "aarpey"),
        RecipeId.VOLUME_UP to listOf("down", "lower", "reduce", "decrease", "softer", "quieter", "quiet", "mute", "off",
            "band", "बंद", "ghata", "घटा", "dheema", "dheemi", "dheere", "धीमा", "धीमी", "धीरे", "తగ్గించ", "tagginch",
            "taggincu", "taggimchu", "bandh", "తగ్గ", "taggi", "taggu"),
        RecipeId.SET_ALARM to listOf("cancel", "delete", "remove", "off", "band", "बंद", "hatao", "hata", "हटा", "mita",
            "मिटा", "stop", "ఆపు", "aapu", "తీసేయ", "teesey", "tisey", "రద్దు", "raddu", "रद्द", "radd"),
        RecipeId.CALENDAR_ADD to listOf("cancel", "delete", "remove", "hatao", "hata", "हटा", "रद्द", "radd", "రద్దు",
            "raddu", "తీసేయ", "teesey", "tisey"),
        RecipeId.NAVIGATE to listOf("cancel"),
    ).plus(app.bharosa.core.match.MoreWords.opposites).mapValues { (_, ws) -> ws.map(::normalize) }

    /**
     * Volume words whose meaning depends on how they are said (review B8). "Less" words lower
     * the volume ("volume kam", "volume kam karo", "set volume to low", "volume takkuva cheyyi")
     * unless they describe it ("volume kam hai", "volume is low", "volume too low": the person
     * wants it louder). "More" words are a complaint that it is too loud when they describe it
     * ("volume is too loud", "volume zyada hai", "volume ekkuva undi"), and a request for louder
     * when they are a command ("volume zyada karo", "volume ekkuva cheyyi"). // needs native check
     */
    private val lessWords = n(listOf("kam", "कम", "kum", "less", "low", "lower", "minimum", "min", "zero", "takkuva",
        "తక్కువ", "thakkuva"))
    private val moreWords = n(listOf("loud", "high", "zyada", "jyada", "jada", "ज़्यादा", "ज्यादा", "जादा", "ekkuva",
        "ఎక్కువ", "yekkuva", "much"))
    /** Words that make a level word a description: "is", "hai", "undi", "too", "bahut"… */
    private val stateAfter = n(listOf("hai", "है", "hain", "हैं", "he", "undi", "ఉంది", "unnadi", "ఉన్నది", "untundi",
        "lag", "lagta", "lagti", "लग", "लगता", "लगती", "raha", "rahi", "ho", "gaya", "gayi", "ayindi", "అయింది"))
    private val stateBefore = n(listOf("is", "too", "very", "so", "bahut", "बहुत", "bohot", "chala", "చాలా", "baga", "చాల",
        "s", "has", "have", "having"))
    private val teluguCommands = n(listOf("cheyyi", "chey", "cheyi", "cheyandi", "cheyyandi", "chesi", "pettu", "చేయి",
        "చెయ్యి", "చేయండి", "చెయ్యండి", "పెట్టు"))

    private fun described(t: List<String>, i: Int) = t.getOrNull(i + 1) in stateAfter || t.getOrNull(i - 1) in stateBefore
    private fun commanded(t: List<String>, i: Int) = t.getOrNull(i + 1).let { hindiCommand(it) || it in teluguCommands }

    private fun oppositeAt(id: RecipeId, t: List<String>): List<Int> {
        val ws = opposites[id] ?: return emptyList()
        val at = t.indices.filter { i -> ws.any { Slots.tokenIs(t[i], it) } }
        val level = if (id != RecipeId.VOLUME_UP) emptyList() else t.indices.filter { i ->
            when (t[i]) {
                in lessWords -> !described(t, i)
                in moreWords -> described(t, i) && !commanded(t, i)
                else -> false
            }
        }
        // "close the map", "map band karo": only right beside the map word, so "hospital close by" still asks for a route.
        val map = if (id != RecipeId.NAVIGATE) emptyList() else t.indices.filter { i ->
            t[i] in navOff && (maxOf(0, i - 2)..minOf(t.lastIndex, i + 2)).any { j -> t[j] in mapWords }
        }
        return at + level + map
    }

    private val navOff = n(listOf("close", "band", "bandh", "बंद", "shut", "off"))
    private val mapWords = n(listOf("map", "maps", "మ్యాప్", "नक्शा", "नक्शे"))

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
            RecipeId.APP_NOTIFICATIONS, RecipeId.MESSAGES_LATE -> findApp(norm)?.let { slots["package"] = it }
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
            else -> app.bharosa.core.match.MoreWords.slots(m.recipe, norm, slots)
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

    /** The slots the keyword readers find for [id] in [text], for a rung that chose [id] another way (the embedding picker). */
    fun slotsFor(id: RecipeId, text: String): Map<String, String> =
        withSlots(Match(id, 1, emptyList()), " " + normalize(text) + " ").slots

    /** The package for an app name a person or the model gave ("WhatsApp" -> com.whatsapp), or null when unknown. */
    fun appPackage(name: String): String? = findApp(normalize(name))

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

/**
 * The spoken yes that every risky step waits for.
 *
 * A whitelist (review B10): the answer is YES only when every word heard is a
 * yes word or a short filler from [yesTokens]/[yesPhrases]/[fillers], with at
 * least one real yes among them. Any NO word still wins (NO). Anything else,
 * one unknown word included ("ok forget it", "haan kyun", "haan ji boliye",
 * "haan hello"), is UNCLEAR: nothing is changed and that request ends; the person can ask again. So a word missing
 * from a list can only cost a question, never an action. Typed text with a
 * "?" anywhere is UNCLEAR too ("haan?", "yes?"). // needs native check
 */
object Confirm {
    // Polite Telugu forms (-ండి) and Hindi "जी" forms are listed whole,
    // because matching is by whole token. // needs native check
    private val yes = listOf(
        "yes", "ok", "okay", "do it", "go ahead",
        "हाँ", "हां", "हा", "ठीक", "करो", "कर दो", "हाँ जी", "जी हाँ",
        "haan", "han", "ha", "theek", "karo", "kar do", "haan ji", "ji haan",
        "అవును", "అవునండి", "సరే", "సరేనండి", "సరేనండీ", "చేయి", "చేయండి", "చెయ్యండి",
        "avunu", "avunandi", "sare", "sarenandi", "cheyyi", "chey", "cheyandi", "cheyyandi",
        // Common polite forms (tester round 3). // needs native check
        "yeah", "yep", "sure", "ओके", "ఓకే", "thik", "haanji", "hanji", "हाँजी", "हांजी",
        "kar dijiye", "kar dijie", "कर दीजिए", "कर दीजिये", "అలాగే", "alage", "alaage",
        "చేసేయండి", "చేసేయి", "cheseyandi", "cheseyi",
        // Whitelist round (review B10). // needs native check
        "kijiye", "kijie", "कीजिए", "कीजिये", "kariye", "karein", "karen", "करिए", "करें",
        "please do", "kar dena", "कर देना", "theek hai", "thik hai", "ठीक है", "zaroor", "zarur", "ज़रूर", "जरूर",
        // Yeses that repeat the question's verb, and other plain yeses (review N8). // needs native check
        "kardo", "jala do", "जला दो", "badha do", "बढ़ा दो", "बढा दो", "khol do", "खोल दो", "chala do", "चला दो",
        "chalega", "चलेगा", "turn it on", "of course", "yup",
        "చెయ్యి", "హా", "వేయండి", "veyyandi", "veyandi", "వెయ్యి", "veyyi", "పెంచండి", "penchandi", "పెంచు", "penchu",
        "తెరవండి", "teravandi",
    ).map(Matcher::normalize)

    /** Single-word yes answers. */
    private val yesTokens = yes.filter { ' ' !in it }.toSet()
    /** Yes answers of two or more words, taken out of the sentence whole: "kar do", "do it", "go ahead". */
    private val yesPhrases = yes.filter { ' ' in it }.map { it.split(' ') }.sortedByDescending { it.size }

    /**
     * Short words allowed beside a yes that do not change it: "haan ji",
     * "yes please", "theek hai", "ok, now do it", "yes I know", "చేయండి సార్",
     * "avunu andi", "haan karo na" (a polite tag after the verb), "accha theek hai".
     * Never enough alone: "ji", "please" or "accha" by itself is UNCLEAR. // needs native check
     */
    private val fillers = listOf(
        "ji", "jee", "जी", "please", "pls", "plz", "hai", "है", "now", "abhi", "अभी", "noted", "i", "know",
        "sir", "sar", "saar", "madam", "सर", "సార్", "andi", "అండి", "అండీ", "bilkul", "बिल्कुल", "बिलकुल",
        "na", "ना", "acha", "accha", "achha", "acchha", "अच्छा", "ippude", "ఇప్పుడే", "ok", "fine",
    ).map(Matcher::normalize).toSet()

    /**
     * Words that ask the question back: "haan? kya?", "yes? what?",
     * "avunu emi", "ok what did you say". Speech engines drop the "?", so a
     * yes word beside one of these is a "pardon?", not a yes: UNCLEAR, asked
     * again (review B7). The whitelist makes these UNCLEAR anyway; the list
     * stays so that the reason is plain. // needs native check
     */
    private val askBack = listOf(
        "what", "sorry", "pardon", "repeat", "again", "huh", "say again", "come again",
        "kya", "क्या", "kya bola", "क्या बोला", "kya kaha", "क्या कहा", "phir se", "फिर से", "fir se",
        "dobara", "दोबारा",
        "emi", "ఏమి", "emiti", "ఏమిటి", "enti", "ఏంటి", "em", "ఏం", "malli", "మళ్ళీ", "మళ్లీ",
        "malli cheppu", "మళ్ళీ చెప్పు",
        // review B10: why, who, how, when; "go on" / "I'm listening"; a phone greeting
        "why", "who", "how", "when", "kyun", "kyon", "kyu", "क्यों", "क्यूँ", "kaise", "कैसे", "kab", "कब",
        "kaun", "कौन", "enduku", "ఎందుకు", "evaru", "ఎవరు", "ela", "ఎలా", "eppudu", "ఎప్పుడు",
        "bolo", "boliye", "bolie", "बोलो", "बोलिए", "बोलिये", "cheppandi", "చెప్పండి", "cheppu", "చెప్పు",
        "hello", "హలో", "हैलो", "हेलो",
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
        // review B10: leave it / let it go
        "forget", "skip", "leave", "let it go",
        // Hindi, Devanagari
        "नहीं", "नही", "नहि", "नहिं", "मत", "रुको", "रुकिए", "रुकिये", "बाद में", "बाद", "रहने दो",
        "छोड़ो", "छोड़ दो", "कैंसल", "छोड़िए", "छोड़िये", "छोड़ दीजिए", "जाने दो", "जाने दीजिए", "जाने दीजिये",
        // Hindi, Roman
        "nahi", "nahin", "nahee", "nahii", "nai", "nhi", "mat", "ruko", "rukiye", "rukie",
        "baad", "baad mein", "baad me", "rehne do", "rahne do", "chhodo", "chodo",
        "chhod do", "chod do", "chhodiye", "chodiye", "chhod dijiye", "chod dijiye", "chhod dijie",
        "jaane do", "jane do", "jaane dijiye", "jane dijiye", "jaane dijie", "jane dijie",
        // Telugu, script
        "వద్దు", "వద్దండి", "వద్దండీ", "కాదు", "కాదండి", "ఆగు", "ఆగండి", "ఆపు", "ఆపండి", "ఆపేయండి",
        "చేయకు", "చేయకండి", "చెయ్యకు", "చెయ్యకండి", "చేయొద్దు", "చెయ్యొద్దు", "చేయవద్దు",
        "తర్వాత", "తరువాత", "ఇప్పుడు కాదు", "లేదు",
        // Telugu, Roman
        "vaddu", "vaddandi", "voddu", "oddu", "kaadu", "kadu", "kaadandi", "aagu", "agu", "aagandi", "aapu",
        "aapandi", "apandi", "aapeyandi", "ledu",
        "cheyaku", "cheyyaku", "cheyakandi", "cheyyoddu", "tarvata", "tarvatha", "taruvata", "taruvatha",
    )

    /** Telugu "leave it" (వదిలేయండి, vadileyi, vadilei, వదిలెయ్): a word starting with one of these is a NO. // needs native check */
    private val noStems = listOf("vadile", "vadili", "vodile", "వదిలే", "వదిలెయ", "వదిలేయ").map(Matcher::normalize)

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
     * True when the whole answer is yes words and fillers, with at least one
     * yes: phrases ("kar do", "do it") are taken out whole first, then every
     * word left must be a single yes word or a filler.
     */
    private fun onlyYes(tokens: List<String>): Boolean {
        var anyYes = false
        var i = 0
        while (i < tokens.size) {
            val ph = yesPhrases.firstOrNull { p -> i + p.size <= tokens.size && tokens.subList(i, i + p.size) == p }
            when {
                ph != null -> { anyYes = true; i += ph.size }
                tokens[i] in yesTokens -> { anyYes = true; i++ }
                tokens[i] in fillers -> i++
                else -> return false
            }
        }
        return anyYes
    }

    /**
     * "No" wins over "yes" when both are heard, so a muddled answer never acts.
     * Laughter, a question back, a typed "?" and any word outside the
     * whitelist are UNCLEAR (asked again), never YES.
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
            hit(no) || naBeforeVerb || tokens.any { t -> noEndings.any { t.endsWith(it) } } ||
                tokens.any { t -> noStems.any { t.startsWith(it) } } -> Answer.NO
            // Typed "haan?" or "yes? ok": a question, not an answer (review B10).
            text.contains('?') || text.contains('？') -> Answer.UNCLEAR
            laughing(tokens) -> Answer.UNCLEAR
            hit(askBack) -> Answer.UNCLEAR
            onlyYes(tokens) -> Answer.YES
            else -> Answer.UNCLEAR
        }
    }
}
