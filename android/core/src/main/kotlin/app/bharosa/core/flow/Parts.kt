package app.bharosa.core.flow

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId

/** The final line of a compound request, and the request's overall ending. */
object Parts {
    /** Short names, used in the read-back for a part that did not get done. */
    val NAMES: Map<RecipeId, Words> = mapOf(
        RecipeId.CALLS_SILENT to Words("Call ringing", "कॉल की घंटी", "కాల్ రింగ్"),               // needs native check
        RecipeId.APP_NOTIFICATIONS to Words("App messages", "ऐप के मैसेज", "యాప్ మెసేజులు"),       // needs native check
        RecipeId.MESSAGES_LATE to Words("App battery limit", "ऐप की बैटरी सीमा", "యాప్ బ్యాటరీ పరిమితి"),  // needs native check
        RecipeId.DATA_SAVER to Words("Internet", "इंटरनेट", "ఇంటర్నెట్"),
        RecipeId.TEXT_TOO_SMALL to Words("Text size", "अक्षरों का आकार", "అక్షరాల సైజు"),          // needs native check
        RecipeId.SCREEN_DIM to Words("Screen brightness", "स्क्रीन की रोशनी", "స్క్రీన్ వెలుతురు"),   // needs native check
        RecipeId.PHONE_FULL to Words("Phone space", "फ़ोन की जगह", "ఫోన్ స్థలం"),                  // needs native check
        RecipeId.TORCH_ON to Words("Torch", "टॉर्च", "టార్చ్"),
        RecipeId.SET_ALARM to Words("Alarm", "अलार्म", "అలారం"),
        RecipeId.VOLUME_UP to Words("Volume", "आवाज़", "వాల్యూమ్"),
        RecipeId.CALENDAR_ADD to Words("Calendar", "कैलेंडर", "క్యాలెండర్"),
        RecipeId.NAVIGATE to Words("Map route", "नक्शे का रास्ता", "మ్యాప్ దారి"),                // needs native check
        // Added 20 Dec. // needs native check (hi, te)
        RecipeId.BLUETOOTH_AUDIO to Words("Bluetooth earphones", "ब्लूटूथ ईयरफ़ोन", "బ్లూటూత్ ఇయర్‌ఫోన్లు"),
        RecipeId.WIFI_OFF to Words("Wi-Fi", "वाई-फ़ाई", "వై-ఫై"),
        RecipeId.MIC_BLOCKED to Words("Microphone", "माइक", "మైక్"),
        RecipeId.CAMERA_BLOCKED to Words("Camera", "कैमरा", "కెమెరా"),
        RecipeId.ROTATE_STUCK to Words("Auto-rotate", "ऑटो-रोटेट", "ఆటో-రొటేట్"),
        RecipeId.KEYBOARD_LANGUAGE to Words("Keyboard language", "कीबोर्ड की भाषा", "కీబోర్డ్ భాష"),
        RecipeId.TIMER to Words("Timer", "टाइमर", "టైమర్"),
        RecipeId.REMINDER to Words("Reminder", "रिमाइंडर", "రిమైండర్"),
        RecipeId.OPEN_APP to Words("Open app", "ऐप खोलना", "యాప్ తెరవడం"),
        RecipeId.CALL_FAMILY to Words("Call", "फ़ोन", "కాల్"),
        RecipeId.CALENDAR_TODAY to Words("Today's calendar", "आज का कैलेंडर", "ఈరోజు క్యాలెండర్"),
    )

    private val INTRO = Words("Here is what I did.", "मैंने यह किया।", "నేను చేసింది ఇది.")   // needs native check

    private fun status(e: Ending): Words = when (e) {
        Ending.FIXED, Ending.DONE -> Words("done", "हो गया", "అయిపోయింది")
        Ending.OPENED_PAGE -> Words("the page is open for you to finish", "पेज खुला है, आप पूरा कीजिए",   // needs native check
            "పేజీ తెరిచి ఉంది, మీరు పూర్తి చేయండి")                                                 // needs native check
        Ending.NO_FAULT -> Words("nothing was wrong", "कोई गड़बड़ी नहीं थी", "ఏ సమస్యా లేదు")          // needs native check
        Ending.DECLINED -> Words("not done, as you said no", "नहीं किया, आपने मना किया",              // needs native check
            "చేయలేదు, మీరు వద్దన్నారు")                                                            // needs native check
        Ending.VERIFY_FAILED -> Words("changed, but still not right", "बदला, पर अभी भी ठीक नहीं",     // needs native check
            "మార్చాను, కానీ ఇంకా సరిగా లేదు")                                                       // needs native check
        else -> Words("not done", "नहीं हुआ", "కాలేదు")                                            // needs native check
    }

    private val SUCCESS = setOf(Ending.FIXED, Ending.DONE, Ending.OPENED_PAGE)

    /**
     * "Here is what I did. 1. Alarm set for 8:00 PM every day. 2. Calendar: not done, as you said no."
     * A part that got done is read back with what it said when it finished
     * (so the time and the title are repeated); any other part by its name and status.
     */
    fun readBack(parts: List<Part>, says: List<Words>): Words {
        fun line(tag: String): String {
            val end = if (tag == "hi") "।" else "."
            return INTRO.get(tag) + parts.mapIndexed { i, p ->
                val said = says.getOrNull(i)?.get(tag).orEmpty()
                val piece = if (p.ending in SUCCESS && said.isNotBlank()) said.trim()
                else (NAMES[p.pick.recipe]?.get(tag) ?: p.pick.recipe.name) + ": " + status(p.ending).get(tag) + end
                " ${i + 1}. $piece"
            }.joinToString("")
        }
        return Words(line("en"), line("hi"), line("te"))
    }

    /** The same ending for every part, or MIXED. */
    fun overall(endings: List<Ending>): Ending = endings.distinct().singleOrNull() ?: Ending.MIXED
}

/**
 * The spoken undo: a short utterance with "undo", "put it back", "वापस" or
 * "వెనక్కి" in it and nothing else but filler ("karo", "please", "చేయి").
 * Checked before the matcher. It is NOT an undo (review B1) when
 * - it is negated or deferred ("don't undo", "undo nahi", "वापस मत करो",
 *   "venakki vaddu"): Confirm.read says NO;
 * - the matcher finds a recipe in it ("whatsapp वापस चालू करो" wants WhatsApp
 *   back on, "torch vapas karo" goes to the torch);
 * - any other word is in it ("ghar wapas le chalo", "call venakki cheyyi",
 *   "wapas aa gaya"): it is about something else.
 * A polite "na" / "ना" at the very end, right after a verb ("undo karo na",
 * "वापस करो ना"), is a "please" and is dropped before these checks. A "na"
 * anywhere else ("undo na karo", "वापस ना करो") is a refusal and is not undo.
 * Even then a spoken undo only asks first (Flow.askUndo); the Undo button is one tap.
 * Kept here, not in Matcher.kt, which belongs to the matcher builder.
 */
object UndoWords {
    private val WORDS = listOf(
        "undo", "put it back", "put back", "put that back", "change it back", "change back",
        "वापस", "वापिस", "पहले जैसा", "wapas", "vapas", "waapas", "wapis", "pehle jaisa",
        "వెనక్కి", "వెనక్కు", "venakki", "venakku",
    ).map(Matcher::normalize)

    /** Words that may stand beside an undo word without changing what it means. // needs native check */
    private val FILLER = listOf(
        // English
        "please", "pls", "it", "that", "this", "the", "last", "change", "changes", "again", "now", "bharosa", "just",
        // Hindi, Devanagari
        "करो", "कर", "दो", "दीजिए", "दीजिये", "कीजिए", "कीजिये", "करें", "करिए", "करिये", "करना", "जी",
        "प्लीज़", "प्लीज", "वो", "वह", "यह", "ये", "इसे", "उसे", "बदलाव", "सब", "फिर", "से",
        // Hindi, Roman
        "karo", "kar", "do", "dijiye", "dijie", "kijiye", "kijie", "karen", "karein", "kariye", "karna", "ji",
        "wo", "woh", "ye", "yeh", "ise", "use", "badlav", "badlaav", "sab", "phir", "fir", "se",
        // Telugu, script
        "చేయి", "చెయ్యి", "చేయండి", "చెయ్యండి", "పెట్టు", "పెట్టండి", "పెట్టేయి", "పెట్టేయండి",
        "మార్చు", "మార్చండి", "అది", "దాన్ని", "ఇది", "దీన్ని", "ప్లీజ్", "మళ్ళీ",
        // Telugu, Roman
        "cheyyi", "chey", "cheyi", "cheyandi", "cheyyandi", "pettu", "pettandi", "petteyi", "petteyandi",
        "marchu", "marchandi", "adi", "danni", "idi", "deenni", "malli",
    ).map(Matcher::normalize).toSet()

    private const val MAX_WORDS = 6

    /** The polite tag "na" (please), only as the last word. // needs native check */
    private val TAG = listOf("na", "naa", "ना").map(Matcher::normalize).toSet()

    /** The verbs a polite tag may follow ("karo na", "kar do na", "करो ना", "दीजिए ना"). */
    private val VERBS = listOf(
        "करो", "कर", "दो", "दीजिए", "दीजिये", "कीजिए", "कीजिये", "करिए", "करिये",
        "karo", "kar", "do", "dijiye", "dijie", "kijiye", "kijie", "kariye",
    ).map(Matcher::normalize).toSet()

    fun isUndo(text: String): Boolean {
        val norm = Matcher.normalize(text)
        val all = norm.split(' ').filter { it.isNotEmpty() }
        val polite = all.size >= 2 && all.last() in TAG && all[all.size - 2] in VERBS
        val tokens = if (polite) all.dropLast(1) else all
        // Read without the polite tag, so "karo na" is not taken as a "no".
        val core = if (polite) tokens.joinToString(" ") else text
        if (tokens.isEmpty() || tokens.size > MAX_WORDS) return false
        // Mark the tokens covered by undo words; every other token must be filler.
        val covered = BooleanArray(tokens.size)
        var found = false
        for (w in WORDS) {
            val ws = w.split(' ')
            for (i in 0..tokens.size - ws.size) {
                if (tokens.subList(i, i + ws.size) == ws) {
                    found = true
                    for (k in ws.indices) covered[i + k] = true
                }
            }
        }
        if (!found) return false
        if (tokens.indices.any { !covered[it] && tokens[it] !in FILLER }) return false
        if (app.bharosa.core.Confirm.read(core) == app.bharosa.core.Confirm.Answer.NO) return false
        if (Matcher.match(core) != null) return false
        return true
    }
}

/**
 * Which recipes have a read-back after their fix (RecipeBridge.verify), and
 * how long to wait before it. Every Fix recipe reads its setting again. Of the
 * Do recipes, only those whose object in app/.../Recipes.kt overrides verify:
 * SET_ALARM (AlarmManager.getNextAlarmClock) and CALENDAR_ADD (CalendarContract
 * Instances when the optional READ_CALENDAR is granted, else CANNOT READ). TORCH_ON, VOLUME_UP and NAVIGATE keep the
 * default verify (= detect, which always says "still to do"), so they get no
 * read-back. VerifyPolicyTest reads Recipes.kt and fails if this list drifts.
 */
object VerifyPolicy {
    val DO_WITH_VERIFY: Set<RecipeId> = setOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD, RecipeId.REMINDER)

    /** The clock app sets the alarm after ACTION_SET_ALARM returns, so read it back a moment later. Guess; tune on the phone. */
    const val ALARM_DELAY_MS = 1500L

    fun hasVerify(id: RecipeId): Boolean = id.kind == RecipeId.Kind.FIX || id in DO_WITH_VERIFY

    fun delayMs(id: RecipeId): Long = if (id == RecipeId.SET_ALARM || id == RecipeId.REMINDER) ALARM_DELAY_MS else 0L
}
