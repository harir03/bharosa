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

    // ---- today / tomorrow ----------------------------------------------

    // Hindi "कल"/"kal" means both yesterday and tomorrow; for a reminder or an
    // appointment it can only be tomorrow. Matched as whole tokens, so "कलम"
    // or "kalyan" never count. // needs native check
    private val todayWords = listOf("today", "aaj", "aj", "आज", "ఈరోజు", "ఈరోజే", "ఈ రోజు", "ఇవాళ", "ఈవేళ", "నేడు",
        "eeroju", "ee roju", "iroju", "ivala", "eevela", "nedu",
        // Telugu with a case ending or "-ే" (only): ఈరోజుకి (for today), ఇవాళే (today itself). // needs native check
        "ఈరోజుకి", "ఈరోజుకు", "ఇవాళే", "ఇవాళ్టికి", "eerojuki", "eerojuku", "ivale", "ivaale").map(::norm)
    private val tomorrowWords = listOf("tomorrow", "kal", "कल", "రేపు", "రేపటి", "రేపటికి", "repu", "repati").map(::norm)

    /**
     * A day word that is being corrected: "आज नहीं कल" (not today, tomorrow),
     * "not today", "kal nahi parso", "రేపు కాదు ఎల్లుండి". The word right after
     * the day, or "not"/"no" right before it, strikes that day. // needs native check
     */
    private val dayAfterNot = listOf("नहीं", "नही", "nahi", "nahin", "nai", "కాదు", "kaadu", "kadu").map(::norm).toSet()
    private val dayBeforeNot = listOf("not", "no").map(::norm).toSet()

    private fun dayIndices(t: List<String>, words: List<String>): List<Int> = words.flatMap { w ->
        val p = w.split(' ')
        (0..t.size - p.size).filter { i -> p.indices.all { t[i + it] == p[it] } }
    }

    /**
     * TODAY or TOMORROW when said (whichever comes first), else null. A day
     * that is struck out is skipped: "आज नहीं कल" is TOMORROW, and "kal nahi
     * parso" (the day after, which is not read) gives null, so the question
     * says no day and the person can say it again.
     */
    fun relativeDay(norm: String): String? {
        val t = tokens(norm)
        fun struck(i: Int, len: Int) = t.getOrNull(i + len) in dayAfterNot || t.getOrNull(i - 1) in dayBeforeNot
        fun first(words: List<String>) = words.flatMap { w ->
            val len = w.split(' ').size
            dayIndices(t, listOf(w)).filterNot { struck(it, len) }
        }.minOrNull() ?: -1
        val today = first(todayWords)
        val tomorrow = first(tomorrowWords)
        return when {
            today < 0 && tomorrow < 0 -> null
            tomorrow < 0 || (today in 0 until tomorrow) -> "TODAY"
            else -> "TOMORROW"
        }
    }

    // ---- time -----------------------------------------------------------

    /** Words that make 1-11 an afternoon or evening hour. */
    private val pmWords = listOf("pm", "evening", "afternoon", "शाम", "दोपहर", "sham", "shaam", "dopahar",
        "dopehar", "సాయంత్రం", "మధ్యాహ్నం", "sayantram", "madhyahnam").map(::norm)
    /** Night words: 12 at night is 00:00, 1-5 at night stay early morning, 6-11 add 12. */
    private val nightWords = listOf("night", "tonight", "रात", "raat", "rat", "రాత్రి", "ratri", "raatri",
        "rathri").map(::norm)
    private val evening = pmWords + nightWords
    private val partOfDay = evening + listOf("am", "morning", "सुबह", "subah", "subha", "ఉదయం", "udayam",
        "పొద్దున", "podduna", "at", "by").map(::norm)
    private val hourCue = listOf("baje", "बजे", "o", "oclock", "am", "pm", "గంట", "గంటలకు", "గంటకు", "గంటకి", "ganta",
        "gantalaku", "gantaki").map(::norm)

    /** A number followed by one of these is a length of time ("in 10 minutes"), never a clock hour. */
    private val minuteUnits = listOf("minute", "minutes", "min", "mins", "minat", "minit", "मिनट", "मिनिट",
        "నిమిష", "నిముష", "nimisham", "nimishala", "nimishallo").map(::norm)
    private val hourUnits = listOf("hour", "hours", "hr", "hrs", "ghanta", "ghante", "ghanton", "घंटा", "घंटे",
        "घंटों", "గంటల్లో", "గంటలో", "gantallo", "gantalo").map(::norm)
    /** Telugu "2 గంటల తర్వాత" (after 2 hours): గంటల is a length only before "after". */
    private val teluguHoursThenAfter = listOf("గంటల", "gantala").map(::norm)
    private val afterWords = listOf("తర్వాత", "తరువాత", "tarvata", "taruvata").map(::norm)
    /** A number followed by one of these is a count ("2 tablets"), never a clock hour. */
    private val countNouns = listOf("tablet", "tablets", "pill", "pills", "goli", "goliyan", "गोली", "गोलियां",
        "गोलियाँ", "మాత్ర", "matra", "mathra", "times", "baar", "बार", "సార్లు", "sarlu", "days", "din", "दिन",
        "రోజు", "roju", "glass", "गिलास", "spoon", "चम्मच").map(::norm)

    private val numberWords: Map<String, Int> = buildMap {
        listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
            .forEachIndexed { i, w -> put(w, i + 1) }
        put("fifteen", 15); put("twenty", 20); put("thirty", 30)
        // Roman "do" (two) is left out: it is also the Hindi "please" verb ending.
        listOf("एक", "दो", "तीन", "चार", "पांच", "छह", "सात", "आठ", "नौ", "दस", "ग्यारह", "बारह")
            .forEachIndexed { i, w -> put(norm(w), i + 1) }
        put(norm("पाँच"), 5); put(norm("छः"), 6); put(norm("पंद्रह"), 15); put(norm("बीस"), 20); put(norm("तीस"), 30)
        listOf("ek", "", "teen", "char", "paanch", "chhe", "saat", "aath", "nau", "das", "gyarah", "barah")
            .forEachIndexed { i, w -> if (w.isNotEmpty()) put(w, i + 1) }
        listOf("ఒకటి", "రెండు", "మూడు", "నాలుగు", "ఐదు", "ఆరు", "ఏడు", "ఎనిమిది", "తొమ్మిది", "పది", "పదకొండు", "పన్నెండు")
            .forEachIndexed { i, w -> put(norm(w), i + 1) }
        listOf("okati", "rendu", "moodu", "nalugu", "aidu", "aaru", "edu", "enimidi", "tommidi", "padi",
            "padakondu", "pannendu").forEachIndexed { i, w -> put(w, i + 1) }
    }

    /** One number heard in the sentence, at token `at`. */
    private class Num(val at: Int, val value: Int, val minute: Int?, val suffix: String, val digits: Boolean)

    private fun digitsToAscii(norm: String) =
        norm.map { if (it.isDigit() && it.code >= 128) '0' + Character.getNumericValue(it) else it }.joinToString("")

    private val digitToken = Regex("^(\\d{1,2})(?::(\\d{2}))?(\\D*)$")

    private fun numbers(t: List<String>): List<Num> {
        val out = mutableListOf<Num>()
        var i = 0
        while (i < t.size) {
            val d = digitToken.find(t[i])
            if (d != null) {
                var minute = d.groupValues[2].takeIf { it.isNotEmpty() }?.toInt()
                val suffix = d.groupValues[3]
                // "7 30": a bare two-digit number right after the hour is its minutes.
                val next = t.getOrNull(i + 1)
                var used = 1
                if (minute == null && suffix.isEmpty() && next != null && Regex("^\\d{2}$").matches(next)) {
                    minute = next.toInt(); used = 2
                }
                out += Num(i, d.groupValues[1].toInt(), minute, suffix, true)
                i += used; continue
            }
            if (t[i].any { it.isDigit() }) { i++; continue }   // 3+ digits, phone numbers and the like
            // Roman "do" is left out of number words, but before a unit of time
            // it can only be two: "do ghante baad", "do minute mein".
            if (t[i] == "do" && (isAny(t.getOrNull(i + 1), hourUnits) || isAny(t.getOrNull(i + 1), minuteUnits))) {
                out += Num(i, 2, null, "", false); i++; continue
            }
            // A part-of-day word is never a number: "दोपहर" starts with "दो" (two).
            if (podOf(t[i]) != null) { i++; continue }
            val n = numberWords[t[i]] ?: numberWords.entries.firstOrNull { (w, _) ->
                w.any { it.code >= 128 } && t[i].startsWith(w) && t[i].length - w.length <= 3
            }?.value
            if (n != null) out += Num(i, n, null, t[i].removePrefix(numberWords.keys.firstOrNull { t[i].startsWith(it) } ?: ""), false)
            i++
        }
        return out
    }

    private fun isAny(token: String?, words: List<String>) = token != null && words.any { tokenIs(token, it) }

    /** Minutes from now when the number is a length of time, else null. */
    private fun lengthMinutes(n: Num, t: List<String>): Int? {
        val next = t.getOrNull(n.at + if (n.digits && n.minute != null && !t[n.at].contains(':')) 2 else 1)
        val unit = n.suffix.ifEmpty { next }
        return when {
            isAny(unit, minuteUnits) -> n.value
            isAny(unit, hourUnits) -> n.value * 60
            isAny(unit, teluguHoursThenAfter) && isAny(t.getOrNull(n.at + 2), afterWords) -> n.value * 60
            else -> null
        }
    }

    private fun isCount(n: Num, t: List<String>) = isAny(n.suffix.ifEmpty { t.getOrNull(n.at + 1) }, countNouns)

    /** Said next to a time word: "at 8", "8 baje", "8 pm", "8:30", "రాత్రి 8", "8 గంటలకు". */
    private fun isCued(n: Num, t: List<String>): Boolean {
        if (n.minute != null && n.digits) return true
        val after = if (n.minute != null) t.getOrNull(n.at + 2) else t.getOrNull(n.at + 1)
        val prev = t.getOrNull(n.at - 1)
        return isAny(n.suffix.takeIf { it.isNotEmpty() }, hourCue + listOf("కి", "కు")) ||
            isAny(after, hourCue) || isAny(prev, partOfDay)
    }

    /**
     * Tokens for reading a clock time. "7 p.m." is normalized to "7 p m", so a
     * "p"/"a" then "m" right after a number becomes "pm pm" / "am am" (two
     * tokens, so token positions stay the same for the matcher).
     */
    private fun clockTokens(norm: String): List<String> {
        val t = tokens(digitsToAscii(norm)).toMutableList()
        for (i in 1 until t.size - 1) {
            if ((t[i] == "p" || t[i] == "a") && t[i + 1] == "m" && t[i - 1].any { it.isDigit() }) {
                val w = t[i] + "m"; t[i] = w; t[i + 1] = w
            }
        }
        return t
    }

    /** A clock time heard in the sentence, and the token index of its number. */
    data class ClockTime(val hour: Int, val minute: Int, val at: Int)

    private enum class Pod { AM, PM, NIGHT, MIDNIGHT }

    private val amWords = listOf("am", "morning", "सुबह", "subah", "subha", "ఉదయం", "udayam", "పొద్దున",
        "podduna").map(::norm)

    private fun podOf(token: String): Pod? = when {
        token == "midnight" -> Pod.MIDNIGHT
        isAny(token, pmWords) -> Pod.PM
        isAny(token, nightWords) -> Pod.NIGHT
        isAny(token, amWords) -> Pod.AM
        else -> null
    }

    /**
     * The part of day that belongs to number [n]. Each part-of-day word goes to
     * the number nearest it (a tie goes to the number after the word, as in
     * "subah 7", "రాత్రి 8"), and [n] takes the nearest of the words it owns.
     * So in "subah 7 baje alarm lagao raat 8 baje dawai" the 7 is morning and
     * "raat" belongs to the 8; with one number in the sentence every word is
     * its own and the nearest wins ("alarm at 6 tomorrow morning ... friday
     * evening" is 06:00).
     */
    private fun podFor(n: Num, nums: List<Num>, t: List<String>): Pod? {
        if (n.suffix == "pm") return Pod.PM
        if (n.suffix == "am") return Pod.AM
        fun dist(a: Num, p: Int) = kotlin.math.abs(a.at - p) * 2 + (if (a.at > p) 0 else 1)
        return t.indices.mapNotNull { p -> podOf(t[p])?.let { p to it } }
            .filter { (p, _) -> nums.minByOrNull { dist(it, p) } === n }
            .minByOrNull { (p, _) -> dist(n, p) }?.second
    }

    private fun resolve(n: Num, nums: List<Num>, t: List<String>): ClockTime? {
        var hour = n.value
        val minute = n.minute ?: 0
        if (hour > 23 || minute > 59) return null
        when (podFor(n, nums, t)) {
            Pod.AM, Pod.MIDNIGHT -> if (hour == 12) hour = 0
            Pod.PM -> if (hour in 1..11) hour += 12
            // "raat 4 baje" is 04:00 and "raat 5 baje" 05:00: nobody calls 17:00
            // "night" (that is "shaam 5"). 5 is the least sure; it stays early
            // morning, the alarm's read-back says the time. 6-11 at night add 12.
            Pod.NIGHT -> if (hour == 12) hour = 0 else if (hour in 6..11) hour += 12
            null -> Unit
        }
        return ClockTime(hour, minute, n.at)
    }

    /** Numbers that may be a clock hour: next to a time word, or else the first digit number. */
    private fun clockNumbers(t: List<String>): Pair<List<Num>, List<Num>> {
        val nums = numbers(t).filter { lengthMinutes(it, t) == null && !isCount(it, t) }
        val cued = nums.filter { isCued(it, t) }
        return nums to cued.ifEmpty { listOfNotNull(nums.firstOrNull { it.digits }) }
    }

    /**
     * Reads a time such as "7", "7:30", "7 30", "7 baje", "subah 6", "8 baje
     * raat", "రాత్రి 8", "ఉదయం 6", "शाम 7", "आठ बजे", "రాత్రి ఎనిమిది గంటలకు".
     * Digits in Devanagari or Telugu script are read too.
     *
     * Which number is the hour: a number next to a time word wins ("take 2
     * tablets at 8 pm" is 20:00). A length of time ("in 10 minutes",
     * "10 मिनट में", "10 నిమిషాల్లో") or a count ("2 tablets") is never the
     * hour; see [inMinutes] for the length. With no time word, the first
     * other digit number counts ("alarm 7"); a number written as a word counts
     * only beside a time word, so "do" or "ek" in ordinary speech is never an hour.
     *
     * Part of day, taken from the word nearest the number (see [podFor]):
     * "pm"/evening words add 12 to 1-11. Night words add 12 to 6-11, keep 1-5
     * (two at night is 02:00) and make 12 midnight (00:00), as do "am" and
     * "midnight". Returns null when there is no hour, and the alarm recipe
     * then asks for it. "Half past" / "साढ़े" are not read yet.
     */
    fun time(norm: String): Pair<Int, Int>? {
        val t = clockTokens(norm)
        val (nums, picks) = clockNumbers(t)
        return picks.firstOrNull()?.let { resolve(it, nums, t) }?.let { it.hour to it.minute }
    }

    /** Every clock time heard, in spoken order, for a sentence with two requests. */
    fun times(norm: String): List<ClockTime> {
        val t = clockTokens(norm)
        val (nums, picks) = clockNumbers(t)
        return picks.mapNotNull { resolve(it, nums, t) }
    }

    /**
     * Minutes from now for a relative time: "in 10 minutes", "after 2 hours",
     * "10 मिनट में", "2 घंटे बाद", "10 నిమిషాల్లో", "2 గంటల తర్వాత". Null when
     * none is said. The matcher puts it in slot "inMinutes" and leaves hour
     * empty, so the alarm recipe asks for a clock time until it reads this slot.
     */
    fun inMinutes(norm: String): Int? {
        val t = tokens(digitsToAscii(norm))
        return numbers(t).firstNotNullOfOrNull { lengthMinutes(it, t) }?.takeIf { it in 1..24 * 60 }
    }

    private fun norm(s: String): String = app.bharosa.core.Matcher.normalize(s)
}
