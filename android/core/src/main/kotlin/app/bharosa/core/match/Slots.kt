package app.bharosa.core.match

/**
 * Slot readers for the keyword matcher: time, daily repeat, day of week,
 * calendar title, alarm label and navigation destination.
 *
 * Every reader takes text already passed through Matcher.normalize (lower
 * case, no punctuation, single spaces) and looks at whole tokens, so it works
 * the same on English, Hindi (Devanagari and Roman) and Telugu (script and
 * Roman). Hindi and Telugu word lists were written by the builder, not a
 * native speaker. // needs native check
 */
object Slots {

    // ---- token matching -------------------------------------------------

    /**
     * One token against one listed word. Indic-script words match the start
     * of a token, because speech output joins suffixes onto the stem
     * (శుక్రవార matches శుక్రవారం and శుక్రవారానికి). Roman words of five or
     * more letters also match a prefix (sukravara matches sukravaram);
     * shorter Roman words must match whole, so "ring" never fires on "bring".
     */
    fun tokenIs(token: String, word: String): Boolean {
        if (word.isEmpty()) return false
        val ascii = word.all { it.code < 128 }
        return if (!ascii || word.length >= 5) token.startsWith(word) else token == word
    }

    fun tokens(norm: String): List<String> = norm.trim().split(' ').filter { it.isNotEmpty() }

    /** Index of the first token that is (or, for a phrase, starts) `word`, or -1. */
    fun indexOf(tokens: List<String>, word: String): Int {
        val parts = word.split(' ')
        for (i in 0..tokens.size - parts.size) {
            var ok = true
            for (k in parts.indices) {
                val last = k == parts.lastIndex
                val t = tokens[i + k]
                // Inner words of a phrase must match whole; the last may take a suffix.
                if (!(if (last) tokenIs(t, parts[k]) else t == parts[k])) { ok = false; break }
            }
            if (ok) return i
        }
        return -1
    }

    private fun any(tokens: List<String>, words: List<String>) = words.any { indexOf(tokens, it) >= 0 }

    // ---- repeat=daily ---------------------------------------------------

    // "రోజూ" (every day) ends in the long ూ, so it does not match "రోజులు" (days).
    private val daily = listOf(
        "every night", "every day", "everyday", "every morning", "every evening", "daily",
        "रोज़", "रोज", "रोजाना", "हर रात", "हर दिन", "हर रोज", "हर सुबह", "हर शाम",
        "roz", "rozana", "roj", "har raat", "har din", "har roz", "har subah", "har sham", "daily",
        "ప్రతి రోజు", "ప్రతిరోజు", "రోజూ", "ప్రతి రాత్రి", "ప్రతి రాత్రీ", "ప్రతి ఉదయం",
        "prathi roju", "prati roju", "prathiroju", "rojoo", "rojuu", "prathi ratri", "prati ratri",
    ).map(::norm)

    fun repeat(norm: String): String? = if (any(tokens(norm), daily)) "daily" else null

    // ---- day of week ----------------------------------------------------

    private val days: List<Pair<String, List<String>>> = listOf(
        "MONDAY" to listOf("monday", "सोमवार", "somvar", "somwar", "సోమవార", "somavara"),
        "TUESDAY" to listOf("tuesday", "मंगलवार", "mangalvar", "mangalwar", "మంగళవార", "mangalavara"),
        "WEDNESDAY" to listOf("wednesday", "बुधवार", "budhvar", "budhwar", "బుధవార", "budhavara"),
        "THURSDAY" to listOf("thursday", "गुरुवार", "बृहस्पतिवार", "वीरवार", "guruvar", "guruwar", "veervar",
            "గురువార", "guruvara"),
        "FRIDAY" to listOf("friday", "शुक्रवार", "shukravar", "shukrawar", "sukravar", "శుక్రవార",
            "sukravara", "shukravara"),
        "SATURDAY" to listOf("saturday", "शनिवार", "shanivar", "shaniwar", "శనివార", "sanivara", "shanivara"),
        "SUNDAY" to listOf("sunday", "रविवार", "इतवार", "ravivar", "raviwar", "itvar", "itwar", "ఆదివార",
            "adivara", "aadivara"),
    ).map { (d, ws) -> d to ws.map(::norm) }

    /** First weekday named, as MONDAY..SUNDAY, or null. */
    fun day(norm: String): String? {
        val t = tokens(norm)
        return days.mapNotNull { (d, ws) -> ws.map { indexOf(t, it) }.filter { it >= 0 }.minOrNull()?.let { d to it } }
            .minByOrNull { it.second }?.first
    }

    // ---- title (calendar) and label (alarm) -----------------------------

    private val linkers = listOf("ke", "ki", "ka", "के", "की", "का", "my", "the", "mera", "meri", "mere",
        "मेरा", "मेरी", "मेरे", "నా", "naa").map(::norm).toSet()

    /** Words that say which doctor or which medicine. */
    private val modifiers = listOf(
        "eye", "eyes", "heart", "teeth", "tooth", "ear", "skin", "knee", "bp", "sugar", "thyroid",
        "आँख", "आंख", "दिल", "दाँत", "दांत", "कान", "घुटन", "बीपी", "शुगर", "थायराइड",
        "aankh", "ankh", "aankhon", "dil", "daant", "dant", "kaan", "ghutne", "sugar",
        "కంటి", "కన్ను", "గుండె", "పళ్ళ", "పంటి", "చెవి", "మోకాలి", "బీపీ", "షుగర్", "థైరాయిడ్",
        "kanti", "gunde", "pallu", "panti", "chevi", "mokali",
    ).map(::norm)

    private val doctorWords = listOf("doctor", "dentist", "daktar", "doctar", "डॉक्टर", "डाक्टर", "डॉक्टर",
        "డాక్టర్", "డాక్టరు", "డాక్టర").map(::norm)
    private val appointmentWords = listOf("appointment", "checkup", "check up", "अपॉइंटमेंट", "अपॉइन्टमेंट",
        "अपोइंटमेंट", "चेकअप", "అపాయింట్‌మెంట్", "అపాయింట్మెంట్", "చెకప్").map(::norm)
    private val medicineWords = listOf("tablet", "medicine", "pill", "pills", "goli", "dawai", "dawa", "davai",
        "गोली", "दवा", "दवाई", "మాత్ర", "మందు", "matra", "mathra", "mandu").map(::norm)

    /** "eye doctor", "आँख के डॉक्टर", "కంటి డాక్టర్", in the person's own words. */
    fun title(norm: String): String? = phrase(norm, doctorWords) ?: phrase(norm, appointmentWords)

    /** "bp tablet", "बीपी की गोली", "బీపీ మాత్ర". */
    fun label(norm: String): String? = phrase(norm, medicineWords)

    private fun phrase(norm: String, heads: List<String>): String? {
        val t = tokens(norm)
        val i = heads.map { indexOf(t, it) }.filter { it >= 0 }.minOrNull() ?: return null
        val headEnd = i + (heads.firstOrNull { indexOf(t, it) == i }?.split(' ')?.size ?: 1) - 1
        var j = i - 1
        while (j >= 0 && t[j] in linkers) j--
        val start = if (j >= 0 && modifiers.any { tokenIs(t[j], it) }) j else i
        return t.subList(start, headEnd + 1).joinToString(" ")
    }

    // ---- destination (navigate) -----------------------------------------

    private val places: List<Pair<String, List<String>>> = listOf(
        "pharmacy" to listOf("pharmacy", "medical shop", "medical store", "chemist", "दवाई की दुकान",
            "दवा की दुकान", "मेडिकल", "dawai ki dukan", "medical", "మందుల షాప", "మెడికల్", "mandula shop"),
        "temple" to listOf("temple", "mandir", "मंदिर", "గుడి", "ఆలయ", "gudi"),
        "bus stand" to listOf("bus stand", "bus stop", "बस स्टैंड", "बस अड्डा", "బస్ స్టాండ", "bus stand"),
        "home" to listOf("home", "ghar", "घर", "ఇంటి", "intiki", "illu"),
        "hospital" to listOf("hospital", "aspatal", "haspatal", "अस्पताल", "हॉस्पिटल", "हस्पताल",
            "ఆసుపత్రి", "ఆస్పత్రి", "హాస్పిటల్", "aasupatri", "asupatri", "aspatri"),
    ).map { (p, ws) -> p to ws.map(::norm) }

    /** The place named first, or "hospital" when none is named. */
    fun destination(norm: String): String {
        val t = tokens(norm)
        return places.mapNotNull { (p, ws) -> ws.map { indexOf(t, it) }.filter { it >= 0 }.minOrNull()?.let { p to it } }
            .minByOrNull { it.second }?.first ?: "hospital"
    }

    // ---- time -----------------------------------------------------------

    private val evening = listOf("pm", "evening", "night", "tonight", "शाम", "रात", "sham", "shaam", "raat",
        "సాయంత్రం", "రాత్రి", "sayantram", "ratri", "raatri").map(::norm)
    private val partOfDay = evening + listOf("am", "morning", "सुबह", "subah", "subha", "ఉదయం", "udayam",
        "పొద్దున", "podduna", "at", "by").map(::norm)
    private val hourCue = listOf("baje", "बजे", "o", "oclock", "am", "pm", "గంట", "ganta", "gantalaku",
        "gantaki").map(::norm)

    private val numberWords: Map<String, Int> = buildMap {
        listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
            .forEachIndexed { i, w -> put(w, i + 1) }
        // Roman "do" (two) is left out: it is also the Hindi "please" verb ending.
        listOf("एक", "दो", "तीन", "चार", "पांच", "छह", "सात", "आठ", "नौ", "दस", "ग्यारह", "बारह")
            .forEachIndexed { i, w -> put(norm(w), i + 1) }
        put(norm("पाँच"), 5); put(norm("छः"), 6)
        listOf("ek", "", "teen", "char", "paanch", "chhe", "saat", "aath", "nau", "das", "gyarah", "barah")
            .forEachIndexed { i, w -> if (w.isNotEmpty()) put(w, i + 1) }
        listOf("ఒకటి", "రెండు", "మూడు", "నాలుగు", "ఐదు", "ఆరు", "ఏడు", "ఎనిమిది", "తొమ్మిది", "పది", "పదకొండు", "పన్నెండు")
            .forEachIndexed { i, w -> put(norm(w), i + 1) }
        listOf("okati", "rendu", "moodu", "nalugu", "aidu", "aaru", "edu", "enimidi", "tommidi", "padi",
            "padakondu", "pannendu").forEachIndexed { i, w -> put(w, i + 1) }
    }

    /**
     * Reads a time such as "7", "7:30", "7 30", "7 baje", "subah 6", "8 baje
     * raat", "రాత్రి 8", "ఉదయం 6", "शाम 7", "आठ बजे", "రాత్రి ఎనిమిది గంటలకు".
     * Digits in Devanagari or Telugu script are read too. Evening words add
     * 12 hours. A number written as a word counts only beside a time word,
     * so "do" or "ek" in ordinary speech is never an hour. Returns null when
     * there is no hour, and the alarm recipe then asks for it. "Half past" /
     * "साढ़े" are not read yet.
     */
    fun time(norm: String): Pair<Int, Int>? {
        val s = norm.map { if (it.isDigit() && it.code >= 128) '0' + Character.getNumericValue(it) else it }
            .joinToString("")
        val t = tokens(s)
        var hour: Int? = null
        var minute = 0
        val m = Regex("(?<!\\d)(\\d{1,2})(?:[: ](\\d{2}))?(?!\\d)").find(s)
        if (m != null) {
            hour = m.groupValues[1].toInt()
            minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        } else {
            for (i in t.indices) {
                val n = numberWords[t[i]] ?: numberWords.entries.firstOrNull { (w, _) ->
                    w.any { it.code >= 128 } && t[i].startsWith(w) && t[i].length - w.length <= 3
                }?.value ?: continue
                val next = t.getOrNull(i + 1)
                val prev = t.getOrNull(i - 1)
                val cued = (next != null && hourCue.any { tokenIs(next, it) }) ||
                    (prev != null && partOfDay.any { tokenIs(prev, it) })
                if (cued) { hour = n; break }
            }
        }
        if (hour == null || hour > 23 || minute > 59) return null
        if (hour in 1..11 && evening.any { indexOf(t, it) >= 0 }) hour += 12
        if (hour == 12 && (indexOf(t, "am") >= 0 || indexOf(t, "midnight") >= 0)) hour = 0
        return hour to minute
    }

    private fun norm(s: String): String = app.bharosa.core.Matcher.normalize(s)
}
