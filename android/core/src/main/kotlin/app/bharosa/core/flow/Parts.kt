package app.bharosa.core.flow

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId

/** The final line of a compound request, and the request's overall ending. */
object Parts {
    /** Short names, used in the read-back for a part that did not get done. */
    val NAMES: Map<RecipeId, Words> = mapOf(
        RecipeId.CALLS_SILENT to Words("Call ringing", "कॉल की घंटी", "కాల్ రింగ్"),               // needs native check
        RecipeId.APP_NOTIFICATIONS to Words("App messages", "ऐप के मैसेज", "యాప్ మెసేజులు"),       // needs native check
        RecipeId.DATA_SAVER to Words("Internet", "इंटरनेट", "ఇంటర్నెట్"),
        RecipeId.TEXT_TOO_SMALL to Words("Text size", "अक्षरों का आकार", "అక్షరాల సైజు"),          // needs native check
        RecipeId.SCREEN_DIM to Words("Screen brightness", "स्क्रीन की रोशनी", "స్క్రీన్ వెలుతురు"),   // needs native check
        RecipeId.TORCH_ON to Words("Torch", "टॉर्च", "టార్చ్"),
        RecipeId.SET_ALARM to Words("Alarm", "अलार्म", "అలారం"),
        RecipeId.VOLUME_UP to Words("Volume", "आवाज़", "వాల్యూమ్"),
        RecipeId.CALENDAR_ADD to Words("Calendar", "कैलेंडर", "క్యాలెండర్"),
        RecipeId.NAVIGATE to Words("Map route", "नक्शे का रास्ता", "మ్యాప్ దారి"),                // needs native check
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
 * The spoken undo: a short utterance (four words at most) with "undo",
 * "put it back", "वापस" or "వెనక్కి" in it. Checked before the matcher, so
 * "torch वापस करो" undoes the last change rather than turning the torch on.
 * Kept here, not in Matcher.kt, which belongs to the matcher builder.
 */
object UndoWords {
    private val WORDS = listOf(
        "undo", "put it back", "put back",
        "वापस", "वापिस", "पहले जैसा", "wapas", "vapas", "waapas", "wapis", "pehle jaisa",
        "వెనక్కి", "వెనక్కు", "venakki", "venakku",
    ).map(Matcher::normalize)

    fun isUndo(text: String): Boolean {
        val norm = Matcher.normalize(text)
        val tokens = norm.split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty() || tokens.size > 4) return false
        val padded = " $norm "
        return WORDS.any { w -> if (w.contains(' ')) padded.contains(" $w ") else w in tokens }
    }
}

/**
 * Which recipes have a read-back after their fix (RecipeBridge.verify), and
 * how long to wait before it. Every Fix recipe reads its setting again. Of the
 * Do recipes, only those whose object in app/.../Recipes.kt overrides verify:
 * SET_ALARM (AlarmManager.getNextAlarmClock) and CALENDAR_ADD (always CANNOT
 * READ: no READ_CALENDAR permission). TORCH_ON, VOLUME_UP and NAVIGATE keep the
 * default verify (= detect, which always says "still to do"), so they get no
 * read-back. VerifyPolicyTest reads Recipes.kt and fails if this list drifts.
 */
object VerifyPolicy {
    val DO_WITH_VERIFY: Set<RecipeId> = setOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD)

    /** The clock app sets the alarm after ACTION_SET_ALARM returns, so read it back a moment later. Guess; tune on the phone. */
    const val ALARM_DELAY_MS = 1500L

    fun hasVerify(id: RecipeId): Boolean = id.kind == RecipeId.Kind.FIX || id in DO_WITH_VERIFY

    fun delayMs(id: RecipeId): Long = if (id == RecipeId.SET_ALARM) ALARM_DELAY_MS else 0L
}
