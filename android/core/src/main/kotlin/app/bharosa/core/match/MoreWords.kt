package app.bharosa.core.match

import app.bharosa.core.Match
import app.bharosa.core.RecipeId
import app.bharosa.core.drive.AppBook

/**
 * Words, tie rules and slots for the recipes added on 20 Dec (six phone
 * fixes, five everyday tasks). Kept out of Matcher.kt so the matcher file
 * only gains four one-line hooks: [lexicon], [opposites], [adjust],
 * [pairWinner] and [slots].
 *
 * Rules that keep the older recipes as they were:
 * - CALL_FAMILY counts only when the sentence asks to make a call ("call my
 *   son", "beta ko phone lagao", "అబ్బాయికి కాల్ చేయి") and names whom; "my son
 *   is coming on Sunday" and "calls don't ring" stay as before.
 * - OPEN_APP counts only for a plain "open <app>" with nothing else in it,
 *   so "open YouTube and search bhajans" still goes to the step-by-step
 *   runner in the app.
 * - REMINDER shares the reminder words with SET_ALARM and wins a tie only
 *   when the person said what to be reminded of, and it is not a medicine,
 *   a doctor's visit or every day ("remind me to pay the bill at 5"). Medicine
 *   reminders stay alarms; "remind me about the doctor on Friday" stays a
 *   calendar entry.
 * - CALENDAR_TODAY counts only with a question or "read" word ("what is on my
 *   calendar today"), so "add ... to the calendar" stays CALENDAR_ADD.
 *
 * Words were written by the builder, not native speakers. // needs native check (every Hindi and Telugu word)
 */
object MoreWords {

    /** Same steps as Matcher.normalize; copied so this object never reads Matcher while Matcher starts up. */
    fun n(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC)
            .lowercase()
            .replace("\u200C", "").replace("\u200D", "")
            .replace(Regex("[\\p{Punct}।॥]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun ns(ws: List<String>) = ws.map(::n).toSet()

    // ---- words ------------------------------------------------------------

    /** Relation words, by the relation slot value they give. // needs native check */
    val relations: List<Pair<String, List<String>>> = listOf(
        "son" to listOf("son", "beta", "bete", "बेटा", "बेटे", "ladka", "लड़का", "koduku", "కొడుకు", "abbayi", "అబ్బాయి"),
        "daughter" to listOf("daughter", "beti", "बेटी", "ladki", "लड़की", "kuthuru", "kooturu", "కూతురు", "ammayi", "అమ్మాయి",
            // Telugu changes the stem's end before -ki: కూతురికి, kuthuriki.
            "kuthur", "kootur", "కూతుర"),
        "wife" to listOf("wife", "patni", "पत्नी", "biwi", "बीवी", "bharya", "భార్య"),
        "husband" to listOf("husband", "pati", "पति", "bhartha", "bharta", "భర్త"),
        "brother" to listOf("brother", "bhai", "भाई", "bhaiya", "भैया", "anna", "అన్న", "tammudu", "తమ్ముడు", "tammud", "thammud", "తమ్ముడ"),
        "sister" to listOf("sister", "behen", "bahen", "बहन", "didi", "दीदी", "akka", "అక్క", "chelli", "చెల్లి"),
        "grandson" to listOf("grandson", "pota", "पोता", "navasa", "नवासा", "manavadu", "మనవడు", "manumadu", "మనుమడు", "manavad", "మనవడ"),
        "granddaughter" to listOf("granddaughter", "poti", "पोती", "navasi", "नवासी", "manavaralu", "మనవరాలు", "manavaral", "మనవరాల"),
        "mother" to listOf("mother", "mom", "mummy", "माँ", "मां", "mummy ji", "amma", "అమ్మ", "अम्मा"),
        "father" to listOf("father", "dad", "papa", "पापा", "pitaji", "पिताजी", "babuji", "बाबूजी", "nanna", "నాన్న"),
    ).map { (r, ws) -> r to ws.map(::n) }

    /** Words for a phone call. "calls" is left out: "calls don't ring" is the ringer complaint. */
    private val callWords = ns(listOf("call", "phone", "ring", "dial", "fone", "कॉल", "काल", "फोन", "फ़ोन", "కాల్", "ఫోన్"))
    /** Verbs that make "call"/"phone" a request to call: "call karo", "phone lagao", "కాల్ చేయి". */
    private val callVerbs = ns(listOf("karo", "kar", "karna", "kardo", "karein", "kijiye", "lagao", "laga", "lagado", "milao",
        "करो", "कर", "करना", "करें", "कीजिए", "लगाओ", "लगा", "मिलाओ",
        "cheyyi", "chey", "cheyi", "cheyandi", "cheyyandi", "kalupu", "kalapandi",
        "చేయి", "చెయ్యి", "చేయండి", "చెయ్యండి", "కలుపు", "కలపండి",
        // "phone mat karo", "call cheyyaku": still the call request, which the matcher then refuses.
        "mat", "मत", "cheyyaku", "cheyaku", "చేయకు", "చెయ్యకు"))
    /** Words that may come before the call word at the start: "please call my son". */
    private val callLead = ns(listOf("please", "can", "could", "you", "bharosa", "just", "now", "abhi", "zara", "jara",
        // "don't call my son", "never call Ravi": still a call request, which the matcher then refuses.
        "don", "t", "dont", "do", "not", "never"))
    /** Never a name after "call": "call me", "phone karo mujhe". */
    private val notNames = ns(listOf("me", "him", "her", "them", "us", "it", "someone", "somebody", "back", "now", "please",
        "my", "the", "to", "a", "on", "up", "and", "is", "was", "not", "from", "when", "who", "mujhe", "mujhko", "मुझे", "humein",
        "naaku", "నాకు", "nannu", "నన్ను", "ko", "को", "ki", "ka", "ke", "से", "se", "lo", "లో", "maa", "మా", "naa", "నా",
        "mera", "meri", "mere", "मेरा", "मेरी", "मेरे", "is", "kya", "क्या", "emi", "ఏమి", "nahi", "नहीं", "ledu", "లేదు"))
    private val koWords = ns(listOf("ko", "को"))
    private val englishLinks = ns(listOf("my", "to", "the", "up"))

    private val openWords = ns(listOf("open", "launch", "start", "kholo", "kholiye", "khol", "kholna", "kholdo",
        "खोलो", "खोलिए", "खोलिये", "खोल", "खोलना", "teruvu", "teravu", "teravandi", "teruvandi", "open cheyyi",
        "తెరువు", "తెరవు", "తెరవండి", "తెరు"))
    /** Words that may stand beside "open <app>" without making it a longer task. */
    private val openFillers = ns(listOf("please", "the", "app", "application", "my", "for", "me", "bharosa", "now", "just",
        "karo", "kar", "do", "dijiye", "dijie", "kijiye", "na", "ji", "abhi", "zara", "जरा", "ज़रा", "करो", "कर", "दो", "दीजिए",
        "कीजिए", "जी", "अभी", "ऐप", "एप", "cheyyi", "chey", "cheyandi", "cheyyandi", "andi", "ippudu", "యాప్", "చేయి",
        "చేయండి", "అండి", "ఇప్పుడు", "ni", "ని", "ను", "nu", "can", "you", "could", "up",
        // "don't open WhatsApp", "WhatsApp mat kholo": still the open request, which the matcher then refuses.
        "don", "t", "dont", "do", "not", "never", "mat", "मत", "vaddu", "వద్దు"))

    private val timerWords = listOf("timer", "टाइमर", "टायमर", "taimar", "టైమర్", "countdown", "stopwatch timer")
    private val reminderWords = listOf("remind me", "reminder", "remind me to", "set a reminder", "रिमाइंडर", "rimainder",
        "याद दिला", "yaad dila", "yaad dilana", "yaad dilao", "గుర్తు చేయ", "గుర్తు చెయ్య", "gurthu cheyyi",
        "gurthu chey", "gurtu cheyyi", "రిమైండర్")
    /** The reminder words SET_ALARM also has (Matcher.kt): a tie between the two is settled by [pairWinner]. */
    private val sharedReminder = ns(listOf("remind me", "reminder", "याद दिला", "yaad dila", "yaad dilana", "yaad dilao",
        "గుర్తు చేయ", "గుర్తు చెయ్య", "gurthu cheyyi", "gurthu chey", "gurtu cheyyi"))

    private val questionWords = ns(listOf("what", "what s", "whats", "which", "read", "tell", "show", "any", "anything",
        "kya", "क्या", "kaun", "batao", "bataiye", "बताओ", "बताइए", "padho", "padhkar", "पढ़ो", "पढ़कर", "suna", "sunao", "सुनाओ",
        "emi", "emiti", "em", "ఏమి", "ఏమిటి", "ఏం", "ఏమున్నా", "emunnayi", "cheppu", "cheppandi", "చెప్పు", "చెప్పండి",
        "chaduvu", "chadavandi", "చదువు", "చదవండి", "vinipinchu", "వినిపించు"))

    private val languageWords: List<Pair<String, List<String>>> = listOf(
        "te" to listOf("telugu", "తెలుగు", "तेलुगु", "तेलगु"),
        "hi" to listOf("hindi", "हिंदी", "हिन्दी", "హిందీ"),
        "en" to listOf("english", "इंग्लिश", "अंग्रेज़ी", "अंग्रेजी", "angrezi", "ఇంగ్లీష్", "ఇంగ్లిష్", "ఆంగ్ల", "angla"),
    ).map { (l, ws) -> l to ws.map(::n) }

    /** "keeps turning", "baar baar ghoom", "malli malli tirugutundi": the person wants the screen to stay still. */
    private val stillWords = listOf("keeps", "keep turning", "keeps turning", "again and again", "stop rotating", "stop turning",
        "lock rotation", "lock the screen rotation", "stay still", "baar baar", "बार बार", "बार-बार", "ruk", "malli malli",
        "మళ్ళీ మళ్ళీ", "మళ్లీ మళ్లీ", "aapu", "ఆపు", "rok", "रोक", "roko", "रोको")

    val lexicon: Map<RecipeId, List<String>> = mapOf(
        RecipeId.BLUETOOTH_AUDIO to listOf(
            "bluetooth", "earphone", "earphones", "headphone", "headphones", "earbuds", "buds", "headset", "airpods", "neckband",
            "ब्लूटूथ", "ईयरफोन", "इयरफोन", "हेडफोन", "ईयरबड", "blutooth", "bluetuth",
            "బ్లూటూత్", "ఇయర్‌ఫోన్", "ఇయర్ ఫోన్", "హెడ్‌ఫోన్", "హెడ్ ఫోన్", "ఇయర్‌బడ్",
        ),
        RecipeId.WIFI_OFF to listOf(
            "wifi", "wi fi", "wireless", "router", "वाईफाई", "वाई फाई", "वाइफाइ", "वाई-फाई", "waifai", "vaifai",
            "వైఫై", "వై ఫై", "వై-ఫై",
        ),
        RecipeId.MIC_BLOCKED to listOf(
            "mic", "microphone", "can t hear me", "cannot hear me", "can not hear me", "not hear me", "my voice",
            "माइक", "मेरी आवाज़", "मेरी आवाज", "meri awaaz", "meri awaz", "maik",
            "మైక్", "మైక్రోఫోన్", "నా గొంతు", "naa gonthu", "naa voice",
        ),
        RecipeId.CAMERA_BLOCKED to listOf(
            "camera", "front camera", "video call camera", "camera black", "कैमरा", "कैमरे", "kaimra", "camra",
            "కెమెరా", "కేమెరా",
        ),
        RecipeId.ROTATE_STUCK to listOf(
            "rotate", "rotation", "auto rotate", "autorotate", "sideways", "landscape", "screen turn", "screen not turning",
            "screen keeps turning", "screen ghoom", "screen ghum", "घूम", "घुम", "घूमती", "घूमता", "ghoom", "ghum nahi", "ghoomti",
            "రొటేట్", "తిరగ", "తిరుగ", "tirugutundi", "tirugatledu", "tiragatledu", "screen tirug", "pakkaki",
            "keeps turning", "keeps rotating", "lock rotation",
        ),
        RecipeId.KEYBOARD_LANGUAGE to listOf(
            "keyboard", "typing language", "type in", "typing", "कीबोर्ड", "की बोर्ड", "टाइपिंग", "keybord",
            "కీబోర్డ్", "కీ బోర్డ్", "టైపింగ్",
        ),
        RecipeId.TIMER to timerWords,
        RecipeId.REMINDER to reminderWords,
        RecipeId.OPEN_APP to openWords.toList(),
        RecipeId.CALL_FAMILY to callWords.toList() + relations.flatMap { it.second },
        RecipeId.CALENDAR_TODAY to listOf(
            "calendar", "schedule", "agenda", "programme", "program", "plans", "plan for today", "what do i have",
            "what is on", "what s on", "whats on", "कैलेंडर", "कार्यक्रम", "प्रोग्राम", "आज क्या", "aaj kya", "aaj ka program",
            "క్యాలెండర", "ఈరోజు ఏమ", "ప్రోగ్రామ్", "షెడ్యూల్", "eeroju emi", "ivala emi",
        ),
    )

    /** Words that ask for the opposite of a new Do ("stop the timer", "close WhatsApp"): no recipe does that. // needs native check */
    val opposites: Map<RecipeId, List<String>> = mapOf(
        RecipeId.TIMER to listOf("cancel", "stop", "off", "band", "बंद", "bandh", "hatao", "हटा", "रद्द", "radd", "ఆపు", "aapu",
            "రద్దు", "raddu", "తీసేయ", "teesey"),
        RecipeId.REMINDER to listOf("cancel", "delete", "remove", "hatao", "हटा", "रद्द", "radd", "రద్దు", "raddu", "తీసేయ", "teesey"),
        RecipeId.OPEN_APP to listOf("close", "band", "बंद", "bandh", "shut", "quit", "exit", "మూసేయ", "moosey", "मूँद"),
    )

    // ---- the reads the hooks use --------------------------------------------

    private fun t(norm: String) = Slots.tokens(norm)
    private fun has(tokens: List<String>, words: Collection<String>) = words.any { Slots.indexOf(tokens, it) >= 0 }

    /** The relation named first ("son", "daughter"...), or null. */
    fun relation(norm: String): String? {
        val tk = t(norm)
        return relations.mapNotNull { (r, ws) -> ws.map { Slots.indexOf(tk, it) }.filter { it >= 0 }.minOrNull()?.let { r to it } }
            .minByOrNull { it.second }?.first
    }

    private fun isRelation(tok: String) = relations.any { (_, ws) -> ws.any { Slots.tokenIs(tok, it) } }
    /** "call", "phone", "phones"; Indic words whole, so "ఫోన్‌పే" (PhonePe) is not one. */
    private fun isCallWord(tok: String?) = tok != null && callWords.any {
        if (it.all { c -> c.code < 128 }) Slots.tokenIs(tok, it) && tok.length - it.length <= 1 else tok == it
    }

    /** True when the sentence asks to make a call: the call word first (after "please"), or followed by a call verb. */
    fun callIntent(tokens: List<String>): Boolean = tokens.indices.any { i ->
        val next = tokens.getOrNull(i + 1)
        isCallWord(tokens[i]) && (next in callVerbs ||
            // At the start, "phone" is mostly the noun ("phone has low volume"): only "phone my son", "phone to Ravi".
            (tokens.subList(0, i).all { it in callLead } &&
                (tokens[i] in verbFirst || next in englishLinks || (next != null && isRelation(next)))))
    }

    /** Call words that are a verb at the start of an English request: "call Ravi", "dial my son". */
    private val verbFirst = ns(listOf("call", "dial"))

    /**
     * Whom to call, by name, when one is said: "call Ravi", "Ravi ko phone karo", "రవికి కాల్ చేయి",
     * "call my son Ravi". Null when only a relation, or nobody, is named.
     */
    fun callName(norm: String): String? {
        val tk = t(norm)
        val i = tk.indexOfFirst { isCallWord(it) }
        if (i < 0) return null
        fun ok(w: String?) = w != null && w !in notNames && !isRelation(w) && !isCallWord(w) && w !in callVerbs &&
            w.none { it.isDigit() } && w.length >= 2
        // English: "call Ravi", "call my son Ravi", "phone to Ravi": past "my"/"to"/"the" and a relation only.
        var j = i + 1
        while (j < tk.size && (tk[j] in englishLinks || isRelation(tk[j]))) j++
        if (tk[i] in verbFirst && tk.getOrNull(i + 1) !in callVerbs && ok(tk.getOrNull(j))) return tk[j]
        // Hindi: "Ravi ko call karo"; Telugu: "రవికి కాల్ చేయి", "raviki call cheyyi".
        val before = (0 until i).reversed().map { tk[it] }.firstOrNull { it !in koWords && it !in callLead }
        if (before != null && tk.subList(0, i).any { it in koWords }) return before.takeIf(::ok)
        if (before != null) {
            val stem = listOf("కి", "కు", "ki", "ku").firstOrNull { before.endsWith(it) && before.length > it.length + 1 }
                ?.let { before.removeSuffix(it) }
            if (stem != null && ok(stem) && !isRelation(before)) return stem
        }
        return null
    }

    /**
     * True when the sentence is only "open <app>": an open word, an app from
     * [AppBook], and fillers. Anything more ("and search bhajans") is a task
     * for the step runner, not this recipe.
     */
    fun plainOpen(norm: String): Boolean {
        val tk = t(norm)
        if (tk.isEmpty() || !has(tk, openWords)) return false
        val (_, word) = AppBook.mentioned(norm) ?: return false
        val appToks = n(word).split(' ')
        val at = (0..tk.size - appToks.size).firstOrNull { k -> appToks.indices.all { Slots.tokenIs(tk[k + it], appToks[it]) } } ?: return false
        val rest = tk.filterIndexed { k, _ -> k !in at until at + appToks.size }
        return rest.all { w -> w in openWords || w in openFillers }
    }

    /** The language the person wants the keyboard in: "te", "hi", "en", or null. */
    fun language(norm: String): String? {
        val tk = t(norm)
        return languageWords.mapNotNull { (l, ws) -> ws.map { Slots.indexOf(tk, it) }.filter { it >= 0 }.minOrNull()?.let { l to it } }
            .minByOrNull { it.second }?.first
    }

    /** "still" when the screen keeps turning and should stop; else "rotate". */
    fun rotateWant(norm: String): String = if (has(t(norm), ns(stillWords))) "still" else "rotate"

    // ---- timer length -----------------------------------------------------

    private val minuteUnit = ns(listOf("minute", "minutes", "min", "mins", "minat", "minit", "मिनट", "मिनिट", "నిమిష", "నిముష",
        "nimisham", "nimishalu", "nimishala"))
    private val secondUnit = ns(listOf("second", "seconds", "sec", "secs", "सेकंड", "सेकेंड", "सेकण्ड", "సెకన్", "సెకండ్", "sekan", "sekand"))
    private val hourUnit = ns(listOf("hour", "hours", "hr", "hrs", "ghanta", "ghante", "घंटा", "घंटे", "గంట", "ganta", "gantalu"))
    private val halfWords = ns(listOf("half", "aadha", "आधा", "आधे", "ara", "అర"))
    private val andWords = ns(listOf("and", "aur", "और", "mariyu"))
    /** One and a half, two and a half, in one word ("dedh ghanta", "ఒకటిన్నర గంట"), in halves. */
    private val halves: Map<String, Int> = mapOf("dedh" to 3, "derh" to 3, "डेढ़" to 3, "डेढ" to 3, "dhai" to 5, "dhaai" to 5, "ढाई" to 5,
        "okatinnara" to 3, "ఒకటిన్నర" to 3, "rendunnara" to 5, "రెండున్నర" to 5).mapKeys { n(it.key) }
    private val small: Map<String, Int> = buildMap {
        listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten").forEachIndexed { i, w -> put(w, i + 1) }
        put("fifteen", 15); put("twenty", 20); put("thirty", 30); put("forty", 40); put("forty five", 45); put("sixty", 60)
        listOf("एक", "दो", "तीन", "चार", "पांच", "छह", "सात", "आठ", "नौ", "दस").forEachIndexed { i, w -> put(n(w), i + 1) }
        put(n("पाँच"), 5); put(n("पंद्रह"), 15); put(n("बीस"), 20); put(n("तीस"), 30); put(n("चालीस"), 40)
        listOf("ek", "", "teen", "char", "paanch", "chhe", "saat", "aath", "nau", "das").forEachIndexed { i, w -> if (w.isNotEmpty()) put(w, i + 1) }
        put("pandrah", 15); put("bees", 20); put("tees", 30)
        listOf("ఒక", "రెండు", "మూడు", "నాలుగు", "ఐదు", "ఆరు", "ఏడు", "ఎనిమిది", "తొమ్మిది", "పది").forEachIndexed { i, w -> put(n(w), i + 1) }
        listOf("oka", "rendu", "moodu", "nalugu", "aidu", "aaru", "edu", "enimidi", "tommidi", "padi").forEachIndexed { i, w -> put(w, i + 1) }
        put(n("పదిహేను"), 15); put(n("ఇరవై"), 20); put(n("ముప్పై"), 30); put("padihenu", 15); put("iravai", 20); put("muppai", 30)
    }

    private fun numberAt(tk: List<String>, i: Int): Int? {
        val w = tk.getOrNull(i) ?: return null
        val ascii = w.map { if (it.isDigit() && it.code >= 128) '0' + Character.getNumericValue(it) else it }.joinToString("")
        Regex("^(\\d{1,4})").find(ascii)?.let { return it.groupValues[1].toInt() }
        return small[w] ?: small.entries.firstOrNull { (k, _) -> k.any { it.code >= 128 } && w.startsWith(k) && w.length - k.length <= 3 }?.value
    }

    private fun unitOf(w: String?): Char? = when {
        w == null -> null
        minuteUnit.any { Slots.tokenIs(w, it) } -> 'm'
        secondUnit.any { Slots.tokenIs(w, it) } -> 's'
        hourUnit.any { Slots.tokenIs(w, it) } -> 'h'
        else -> null
    }

    /**
     * The length of a timer in seconds: "10 minutes", "1 minute 30 seconds",
     * "half an hour", "5 मिनट", "పది నిమిషాలు", "2 ghante". Null when none is said.
     */
    fun timerSeconds(norm: String): Int? {
        val tk = t(norm)
        var total = 0
        var any = false
        for (i in tk.indices) {
            val u = unitOf(tk[i]) ?: continue
            // A digit joined to its unit: "10min", "30sec".
            // "half an hour", "aadha ghanta", "అర గంట": half of the unit.
            val half = tk.getOrNull(i - 1) in halfWords || tk.getOrNull(i - 2) in halfWords
            // "10 minutes", "a minute", "ek minute": the number before the unit.
            val num = numberAt(tk, i - 1) ?: (if (tk.getOrNull(i - 1) in setOf("a", "an", "ek")) 1 else null)
            val secs = when (u) { 'h' -> 3600; 'm' -> 60; else -> 1 }
            // "2 and a half minutes", "one and a half hours": the whole number before "and a half".
            val whole = if (tk.getOrNull(i - 1) in halfWords) {
                var j = i - 2
                if (tk.getOrNull(j) in setOf("a", "an")) j--
                if (tk.getOrNull(j) in andWords) numberAt(tk, j - 1) else null
            } else null
            // "1 hour and a half": the half after the unit.
            val halfAfter = tk.getOrNull(i + 1) in andWords &&
                (tk.getOrNull(i + 2) in halfWords || (tk.getOrNull(i + 2) in setOf("a", "an") && tk.getOrNull(i + 3) in halfWords))
            when {
                tk.getOrNull(i - 1) in halves -> { total += halves.getValue(tk[i - 1]) * secs / 2; any = true }
                half && numberAt(tk, i - 1) == null -> { total += (whole ?: 0) * secs + secs / 2; any = true }
                num != null -> { total += num * secs + (if (halfAfter) secs / 2 else 0); any = true }
            }
        }
        if (!any) Regex("^(\\d{1,3})(min|mins|m|sec|secs|s)$").let { re ->
            tk.firstNotNullOfOrNull { re.find(it) }?.let { m ->
                total = m.groupValues[1].toInt() * (if (m.groupValues[2].startsWith("m")) 60 else 1); any = true
            }
        }
        return if (any && total > 0) total else null
    }

    // ---- what to be reminded of ------------------------------------------------

    private val medicine = ns(listOf("tablet", "tablets", "medicine", "pill", "pills", "goli", "dawai", "dawa", "davai", "गोली",
        "दवा", "दवाई", "మాత్ర", "మందు", "matra", "mathra", "mandu", "injection", "insulin"))
    private val doctorish = ns(listOf("doctor", "dentist", "appointment", "checkup", "daktar", "डॉक्टर", "डाक्टर", "अपॉइंटमेंट",
        "డాక్టర", "అపాయింట్"))
    private val wakeWords = ns(listOf("wake", "jaga", "जगा", "utha", "उठा", "lepu", "లేపు", "alarm", "अलार्म", "అలారం", "అలారమ"))
    /** Words that end the "what" of "remind me to ...": times, days and the like. */
    private val whatStops = ns(listOf("at", "on", "in", "after", "before", "by", "tomorrow", "today", "tonight", "every", "this",
        "next", "morning", "evening", "night", "afternoon", "am", "pm", "baje", "बजे", "kal", "कल", "aaj", "आज", "subah", "सुबह",
        "shaam", "sham", "शाम", "raat", "रात", "dopahar", "दोपहर", "ko", "को", "రేపు", "repu", "ఈరోజు", "eeroju", "ivala",
        "ఉదయం", "udayam", "సాయంత్రం", "sayantram", "రాత్రి", "ratri", "గంటలకు", "gantalaku", "ki", "కి", "please"))
    private val whatLeads = ns(listOf("to", "for", "about"))
    private val whatSkips = ns(listOf("to", "about", "for", "of", "the", "my", "ki", "ka", "ke", "की", "का", "के", "ani", "అని",
        "ani", "mujhe", "मुझे", "naaku", "నాకు", "that", "i", "need", "have", "should", "must", "set", "a", "reminder"))

    /**
     * What the person wants to be reminded of, in their words: "pay the electricity bill",
     * "बिजली का बिल भरना", "కరెంట్ బిల్ కట్టాలని". Null when nothing is said beyond the time.
     */
    fun reminderWhat(norm: String): String? {
        val tk = t(norm)
        val words = sharedReminder.map { it } + ns(listOf("remind me to", "reminder to", "reminder for", "remind me about",
            "रिमाइंडर", "rimainder", "రిమైండర్"))
        val at = words.map { Slots.indexOf(tk, it) to it }.filter { it.first >= 0 }.minByOrNull { it.first } ?: return null
        val end = at.first + at.second.split(' ').size
        val english = tk[at.first] in setOf("remind", "reminder")
        val piece = if (english) {
            // "remind me to X at 5": the words after, up to a time or day word.
            val after = tk.drop(end).dropWhile { it in whatSkips }
            after.takeWhile { it !in whatStops && it.none(Char::isDigit) }.ifEmpty {
                // "remind me at 12 pm to take my bag", "set a reminder at 4 for gas booking": the words after "to"/"for".
                val k = after.indexOfFirst { it in whatLeads }
                if (k < 0) emptyList() else after.drop(k + 1).dropWhile { it in whatSkips }.takeWhile { it !in whatStops && it.none(Char::isDigit) }
            }
        } else {
            // "5 baje bill bharna yaad dilana", "రేపు 5 కి బిల్ కట్టమని గుర్తు చేయి": the words before.
            tk.take(at.first).reversed().takeWhile { it !in whatStops && it.none(Char::isDigit) }.reversed()
                .dropWhile { it in whatSkips }
        }
        val words2 = piece.dropLastWhile { it in whatSkips }.take(6)
        return words2.joinToString(" ").takeIf { it.isNotBlank() }
    }

    private fun isMedicineOrDoctor(s: String) = t(s).any { w -> (medicine + doctorish).any { Slots.tokenIs(w, it) } }

    /** A reminder of something else than a medicine, a doctor's visit, waking up, or every day. */
    fun plainReminder(norm: String): Boolean {
        val what = reminderWhat(norm) ?: return false
        val tk = t(norm)
        if (isMedicineOrDoctor(norm) || isMedicineOrDoctor(what)) return false
        if (tk.any { w -> wakeWords.any { Slots.tokenIs(w, it) } }) return false
        if (Slots.repeat(norm) != null) return false
        return Slots.inMinutes(norm) == null
    }

    // ---- hooks --------------------------------------------------------------

    /**
     * Matcher.scoreAll's hook: drops a new recipe whose words were heard but
     * whose rule does not hold, and adds evidence like the matcher's own bonuses.
     */
    fun adjust(m: Match, norm: String, tokens: List<String>): Match {
        if (m.score <= 0) return m
        fun drop() = m.copy(score = 0)
        fun plus(k: Int) = m.copy(score = m.score + k)
        return when (m.recipe) {
            RecipeId.CALL_FAMILY ->
                if (!callIntent(tokens) || (relation(norm) == null && callName(norm) == null)) drop() else plus(1)
            // Beats the app's own words ("open the camera", "open calendar", "WhatsApp kholo").
            RecipeId.OPEN_APP -> if (plainOpen(norm)) plus(3) else drop()
            RecipeId.REMINDER -> if (!plainReminder(norm)) drop()
                else plus(if (Slots.time(norm) != null) 1 else 0)
            RecipeId.CALENDAR_TODAY -> if (!has(tokens, questionWords)) drop() else plus(1)
            // "WhatsApp camera is black": the app name is the camera's, not a notification complaint.
            RecipeId.MIC_BLOCKED, RecipeId.CAMERA_BLOCKED -> if (AppBook.mentioned(norm) != null) plus(1) else m
            RecipeId.KEYBOARD_LANGUAGE -> if (language(norm) != null) plus(1) else m
            RecipeId.TIMER -> if (timerSeconds(norm) != null) plus(1) else m
            else -> m
        }
    }

    /**
     * Matcher.readClauses' hook for "two requests in one clause": REMINDER and
     * SET_ALARM share their words ("remind me to pay the bill at 5"), so both
     * found in one clause are one request, not two; [pairWinner] keeps one.
     */
    fun sameRequest(found: List<Match>, norm: String): List<Match> {
        val ids = found.map { it.recipe }.toSet()
        if (RecipeId.SET_ALARM !in ids || RecipeId.REMINDER !in ids) return found
        val keep = pairWinner(setOf(RecipeId.SET_ALARM, RecipeId.REMINDER), norm)
        return found.filter { it.recipe != RecipeId.SET_ALARM && it.recipe != RecipeId.REMINDER || it.recipe == keep }
    }

    /** Matcher.pairWinner's last case: two recipes tied, and one of them is new. */
    fun pairWinner(pair: Set<RecipeId>, norm: String): RecipeId? = when {
        pair == setOf(RecipeId.SET_ALARM, RecipeId.REMINDER) -> if (plainReminder(norm)) RecipeId.REMINDER else RecipeId.SET_ALARM
        pair == setOf(RecipeId.DATA_SAVER, RecipeId.WIFI_OFF) -> RecipeId.WIFI_OFF
        pair == setOf(RecipeId.VOLUME_UP, RecipeId.MIC_BLOCKED) -> RecipeId.MIC_BLOCKED
        pair == setOf(RecipeId.VOLUME_UP, RecipeId.BLUETOOTH_AUDIO) -> RecipeId.BLUETOOTH_AUDIO
        pair == setOf(RecipeId.CALENDAR_ADD, RecipeId.CALENDAR_TODAY) -> RecipeId.CALENDAR_TODAY
        pair == setOf(RecipeId.SET_ALARM, RecipeId.TIMER) -> RecipeId.TIMER
        pair == setOf(RecipeId.SCREEN_DIM, RecipeId.ROTATE_STUCK) -> RecipeId.ROTATE_STUCK
        else -> null
    }

    /** Matcher.withSlots' hook for the new recipes. */
    fun slots(id: RecipeId, norm: String, out: MutableMap<String, String>) {
        when (id) {
            RecipeId.MIC_BLOCKED, RecipeId.CAMERA_BLOCKED, RecipeId.OPEN_APP ->
                AppBook.mentioned(norm)?.let { out["app"] = it.first.name }
            RecipeId.ROTATE_STUCK -> out["want"] = rotateWant(norm)
            RecipeId.KEYBOARD_LANGUAGE -> language(norm)?.let { out["lang"] = it }
            RecipeId.TIMER -> timerSeconds(norm)?.let { s ->
                if (s >= 60) out["minutes"] = (s / 60).toString()
                if (s % 60 != 0) out["seconds"] = (s % 60).toString()
            }
            RecipeId.REMINDER -> {
                reminderWhat(norm)?.let { out["what"] = it }
                Slots.time(norm)?.let { (h, m) -> out["hour"] = h.toString(); out["minute"] = m.toString() }
                (Slots.day(norm) ?: Slots.relativeDay(norm))?.let { out["day"] = it }
            }
            RecipeId.CALL_FAMILY -> {
                relation(norm)?.let { out["relation"] = it }
                callName(norm)?.let { out["name"] = it }
            }
            RecipeId.CALENDAR_TODAY -> out["day"] = if (Slots.relativeDay(norm) == "TOMORROW") "TOMORROW" else "TODAY"
            else -> Unit
        }
    }
}
