package app.bharosa.core.fix

import app.bharosa.core.drive.AppBook
import app.bharosa.core.drive.BookApp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/*
 * The everyday tasks added on 20 Dec: timer, reminder, open an app, call a
 * family member, read today's calendar. Each one reads its plan back as a
 * question ("Shall I start a timer for 10 minutes?") and acts only after
 * the yes, like the alarm and calendar plans in DoPlans.kt.
 */

// ---------------------------------------------------------------- timer

/** AlarmClock.ACTION_SET_TIMER: EXTRA_LENGTH is 1 to 86400 seconds. */
data class TimerPlan(val seconds: Int) {
    val readout: String get() = "Timer ${seconds / 60} min ${seconds % 60} s (EXTRA_LENGTH $seconds)"
}

data class TimerDecision(val plan: TimerPlan?, val readout: List<String>, val say: Tri)

object Timer {
    const val MAX_SECONDS = 86_400

    fun seconds(slots: Map<String, String>): Int? {
        val m = Slots.int(slots, "minutes", 0..1440) ?: 0
        val s = Slots.int(slots, "seconds", 0..86400) ?: 0
        val total = m * 60 + s
        return total.takeIf { it in 1..MAX_SECONDS }
    }

    /** "10 minutes", "1 minute 30 seconds", "45 seconds", "2 hours". */
    fun spoken(total: Int): Tri {
        val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
        fun part(n: Int, en: String, ens: String, hi: String, te: String, tes: String) =
            if (n == 0) null else Tri("$n ${if (n == 1) en else ens}", "$n $hi", "$n ${if (n == 1) te else tes}")
        val parts = listOfNotNull(part(h, "hour", "hours", "घंटे", "గంట", "గంటలు"), part(m, "minute", "minutes", "मिनट", "నిమిషం", "నిమిషాలు"),
            part(s, "second", "seconds", "सेकंड", "సెకను", "సెకన్లు"))   // needs native check
        return Tri(parts.joinToString(" ") { it.en }, parts.joinToString(" ") { it.hi }, parts.joinToString(" ") { it.te })
    }

    val ASK_LENGTH = Tri("How long should the timer run? Say it like 'timer for 10 minutes'.",
        "टाइमर कितनी देर का हो? ऐसे बोलिए: '10 मिनट का टाइमर'।",                  // needs native check
        "టైమర్ ఎంతసేపు ఉండాలి? ఇలా చెప్పండి: '10 నిమిషాల టైమర్'.")               // needs native check

    fun plan(slots: Map<String, String>): TimerDecision {
        val s = seconds(slots) ?: return TimerDecision(null, listOf("Task: timer; no length in slots $slots; asking for it"), ASK_LENGTH)
        val p = TimerPlan(s)
        val t = spoken(s)
        return TimerDecision(p, listOf("Task: " + p.readout), Tri("Shall I start a timer for ${t.en}?",
            "क्या मैं ${t.hi} का टाइमर लगा दूँ?",           // needs native check
            "${t.te} టైమర్ పెట్టమంటారా?"))                 // needs native check
    }

    fun done(p: TimerPlan): Tri = spoken(p.seconds).let { t ->
        Tri("The timer for ${t.en} has started.", "${t.hi} का टाइमर शुरू हो गया।", "${t.te} టైమర్ మొదలైంది.") }   // needs native check

    val UNDONE = Tri("I asked the clock app to stop the timer.", "मैंने घड़ी ऐप से टाइमर बंद करने को कहा।",   // needs native check
        "టైమర్ ఆపమని క్లాక్ యాప్‌కి చెప్పాను.")                                                              // needs native check
}

// ---------------------------------------------------------------- reminder

/**
 * REMINDER: something to be reminded of once, at a time. Within the next
 * 24 hours it is an alarm with that label (ACTION_SET_ALARM, the clock app
 * rings it, and AlarmManager.getNextAlarmClock reads it back). Further off
 * it is a calendar entry (ACTION_INSERT, the person taps Save; the calendar
 * app's own notification reminds them), read back through CalendarContract.
 */
enum class ReminderWay { ALARM, CALENDAR }

data class ReminderPlan(val what: String, val at: LocalDateTime, val way: ReminderWay) {
    val alarm: AlarmPlan get() = AlarmPlan(at.hour, at.minute, emptyList(), "Reminder: $what".take(40), true)
    val event: EventPlan get() = EventPlan("Reminder: $what", at, at.plusMinutes(15), true)
    val readout: String get() = "Reminder '$what' at $at by ${way.name.lowercase()}"
}

data class ReminderDecision(val plan: ReminderPlan?, val readout: List<String>, val say: Tri)

object Reminder {
    const val DEFAULT_WHAT = "Bharosa reminder"

    val ASK_TIME = Tri("When should I remind you? Say the time too, like 'remind me at 5 to pay the bill'.",
        "कब याद दिलाऊँ? समय भी बोलिए, जैसे '5 बजे बिल भरना याद दिलाना'।",          // needs native check
        "ఎప్పుడు గుర్తు చేయాలి? సమయం కూడా చెప్పండి, ఉదాహరణకు '5 కి బిల్ కట్టమని గుర్తు చేయి'.")  // needs native check

    private fun day(raw: String?, today: LocalDate): LocalDate? {
        val s = raw?.trim()?.uppercase() ?: return null
        if (s == "TODAY") return today
        if (s == "TOMORROW") return today.plusDays(1)
        val d = DayOfWeek.entries.firstOrNull { it.name == s || (s.length >= 3 && it.name.startsWith(s)) } ?: return null
        return Event.nextDate(today, d)
    }

    fun plan(slots: Map<String, String>, now: LocalDateTime): ReminderDecision {
        val what = Slots.text(slots, "what", 50) ?: DEFAULT_WHAT
        val (h, m) = Slots.clock(slots)
            ?: return ReminderDecision(null, listOf("Task: reminder '$what'; no valid hour; asking for the time"), ASK_TIME)
        val date = day(slots["day"], now.toLocalDate())
        val at = when {
            date != null -> date.atTime(h, m)
            else -> Alarm.nextRing(now, h, m)
        }
        if (!at.isAfter(now)) return ReminderDecision(null, listOf("Task: reminder '$what' at $at is already past; asking again"),
            Tri("That time has already gone today. Please say a later time.", "वह समय आज निकल चुका है। कोई बाद का समय बोलिए।",   // needs native check
                "ఆ సమయం ఈరోజు అయిపోయింది. తర్వాతి సమయం చెప్పండి."))                                                            // needs native check
        val way = if (java.time.Duration.between(now, at).toMinutes() < 24 * 60) ReminderWay.ALARM else ReminderWay.CALENDAR
        val p = ReminderPlan(what, at, way)
        return ReminderDecision(p, listOf("Task: " + p.readout), ask(p, now.toLocalDate()))
    }

    private fun whenWords(p: ReminderPlan, today: LocalDate): Tri {
        val t = Spoken.time(p.at.hour, p.at.minute)
        val d = p.at.toLocalDate()
        return when (d) {
            today -> Tri("today at ${t.en}", "आज ${t.hi}", "ఈరోజు ${t.te}")
            today.plusDays(1) -> Tri("tomorrow at ${t.en}", "कल ${t.hi}", "రేపు ${t.te}")
            else -> Spoken.date(d).let { dd -> Tri("on ${dd.en} at ${t.en}", "${dd.hi} को ${t.hi}", "${dd.te} ${t.te}") }
        }   // needs native check (hi, te)
    }

    fun ask(p: ReminderPlan, today: LocalDate): Tri {
        val w = whenWords(p, today)
        val how = if (p.way == ReminderWay.ALARM) Tri("with an alarm", "अलार्म से", "అలారంతో") else Tri("in the calendar", "कैलेंडर में", "క్యాలెండర్‌లో")
        return Tri("Shall I remind you to ${p.what} ${w.en}, ${how.en}?",
            "क्या मैं ${w.hi} ${how.hi} '${p.what}' याद दिला दूँ?",           // needs native check
            "${w.te} ${how.te} '${p.what}' గుర్తు చేయమంటారా?")                 // needs native check
    }

    fun done(p: ReminderPlan, today: LocalDate): Tri {
        val w = whenWords(p, today)
        return Tri("I will remind you ${w.en}: ${p.what}.", "${w.hi} याद दिलाऊँगा: ${p.what}।", "${w.te} గుర్తు చేస్తాను: ${p.what}.")   // needs native check
    }

    /** The alarm way reads the next alarm; the calendar way reads CalendarContract (null: no READ_CALENDAR). */
    fun verify(p: ReminderPlan, now: LocalDateTime, nextAlarm: LocalDateTime?, zone: ZoneId, found: List<CalEvent>?): Verdict {
        val v = when (p.way) {
            ReminderWay.ALARM -> Alarm.verify(p.alarm, now, nextAlarm)
            ReminderWay.CALENDAR -> Event.verify(p.event, zone, found)
        }
        return if (v.result == Result.PASS) v.copy(say = Checked.line("the reminder is set: ${p.what}.",
            "रिमाइंडर लग गया: ${p.what}।", "రిమైండర్ పెట్టాను: ${p.what}.")) else v      // needs native check
    }
}

// ---------------------------------------------------------------- open an app

/**
 * OPEN_APP: an app from [AppBook] by name. A hand-over app (payments, banks,
 * the store) is only opened: Bharosa says the rest is the person's and never
 * reads or taps inside it.
 */
data class OpenPlan(val app: BookApp?, val asked: String?) {
    val handOver: Boolean get() = app?.handOver == true
}

object OpenApp {
    fun plan(slots: Map<String, String>): OpenPlan {
        val name = Slots.text(slots, "app", 40)
        return OpenPlan(name?.let { AppBook.byName(it) }, name)
    }

    fun ask(p: OpenPlan): Tri {
        val a = p.app?.name ?: p.asked ?: "the app"
        return if (p.handOver) Tri("Shall I open $a? It is a money app, so I will only open it; what you do inside is up to you.",
            "क्या मैं $a खोल दूँ? यह पैसों का ऐप है, इसलिए मैं सिर्फ़ खोलूँगा; उसके अंदर का काम आपका है।",          // needs native check
            "$a తెరవమంటారా? ఇది డబ్బుల యాప్, అందుకే నేను తెరవడం మాత్రమే చేస్తాను; లోపల పని మీదే.")              // needs native check
        else Tri("Shall I open $a?", "क्या मैं $a खोल दूँ?", "$a తెరవమంటారా?")                                 // needs native check
    }

    val WHICH = Tri("Which app should I open? Say its name, like 'open WhatsApp'.",
        "कौन सा ऐप खोलूँ? उसका नाम बोलिए, जैसे 'व्हाट्सएप खोलो'।",          // needs native check
        "ఏ యాప్ తెరవాలి? దాని పేరు చెప్పండి, ఉదాహరణకు 'వాట్సాప్ తెరువు'.")   // needs native check

    fun notInstalled(name: String) = Tri("$name is not on this phone.", "$name इस फ़ोन पर नहीं है।", "$name ఈ ఫోన్‌లో లేదు.")   // needs native check

    fun opened(p: OpenPlan): Tri {
        val a = p.app?.name ?: p.asked ?: ""
        return if (p.handOver) Tri("$a is open. The rest is yours to do; I don't touch money apps.",
            "$a खुल गया। आगे का काम आपका है; मैं पैसों के ऐप नहीं छूता।",              // needs native check
            "$a తెరిచాను. మిగతా పని మీదే; నేను డబ్బుల యాప్‌లను ముట్టను.")                // needs native check
        else Tri("$a is open.", "$a खुल गया।", "$a తెరిచాను.")                       // needs native check
    }
}

// ---------------------------------------------------------------- call a family member

/**
 * CALL_FAMILY: the dialer opens with the number filled in (ACTION_DIAL), and
 * the person presses the green call button. Bharosa never places the call
 * (no ACTION_CALL, no CALL_PHONE permission). The number comes from the
 * family numbers saved in Bharosa, or a contact whose name matches (only
 * with the optional READ_CONTACTS). With neither, the contacts open.
 */
data class Callee(val relation: String?, val name: String?) {
    val any: Boolean get() = relation != null || name != null
}

/** A number found for the callee, and where it came from ("saved family number", "contact 'Ravi'"). */
data class FoundNumber(val number: String, val label: String, val source: String)

data class CallPlan(val callee: Callee, val found: FoundNumber?, val readout: List<String>, val say: Tri)

object CallFamily {
    /** Relation words as spoken back. // needs native check */
    fun relationWords(r: String): Tri = when (r) {
        "son" -> Tri("your son", "आपके बेटे", "మీ అబ్బాయి")
        "daughter" -> Tri("your daughter", "आपकी बेटी", "మీ అమ్మాయి")
        "wife" -> Tri("your wife", "आपकी पत्नी", "మీ భార్య")
        "husband" -> Tri("your husband", "आपके पति", "మీ భర్త")
        "brother" -> Tri("your brother", "आपके भाई", "మీ అన్న/తమ్ముడు")
        "sister" -> Tri("your sister", "आपकी बहन", "మీ అక్క/చెల్లి")
        "grandson" -> Tri("your grandson", "आपके पोते", "మీ మనవడు")
        "granddaughter" -> Tri("your granddaughter", "आपकी पोती", "మీ మనవరాలు")
        "mother" -> Tri("your mother", "आपकी माँ", "మీ అమ్మ")
        "father" -> Tri("your father", "आपके पिता", "మీ నాన్న")
        else -> Tri(r, r, r)
    }

    fun callee(slots: Map<String, String>) = Callee(Slots.text(slots, "relation", 20)?.lowercase(), Slots.text(slots, "name", 30))

    fun who(c: Callee): Tri = when {
        c.name != null && c.relation != null -> relationWords(c.relation).let { r ->
            Tri("${c.name} (${r.en})", "${c.name} (${r.hi})", "${c.name} (${r.te})") }
        c.name != null -> Tri(c.name, c.name, c.name)
        c.relation != null -> relationWords(c.relation)
        else -> Tri("them", "उन्हें", "వారికి")
    }

    /** Only the last four digits are said aloud and shown, so a mistake is caught without reading the whole number to the room. */
    fun lastDigits(number: String): String = number.filter { it.isDigit() }.takeLast(4)

    fun plan(c: Callee, found: FoundNumber?, canReadContacts: Boolean): CallPlan {
        val w = who(c)
        val lines = listOf("Callee: relation ${c.relation ?: "-"}, name ${c.name ?: "-"}",
            "Number: " + (found?.let { "…${lastDigits(it.number)} from ${it.source}" } ?: "none found"),
            "Contacts (READ_CONTACTS, optional): " + if (canReadContacts) "may read" else "not granted",
            "Plan: " + if (found != null) "ACTION_DIAL with the number; the person presses call (Bharosa never calls)" else "open Contacts for the person to find them")
        if (!c.any) return CallPlan(c, null, lines, Tri("Whom should I call? Say like 'call my son'.",
            "किसे फ़ोन करूँ? ऐसे बोलिए: 'बेटे को फ़ोन लगाओ'।", "ఎవరికి కాల్ చేయాలి? ఇలా చెప్పండి: 'అబ్బాయికి కాల్ చేయి'."))   // needs native check
        val d = found?.let { lastDigits(it.number) }
        val say = if (found != null) Tri("Shall I open the phone with ${w.en}'s number, ending $d, ready? You press the green call button.",
            "क्या मैं ${w.hi} का नंबर, आख़िर में $d, फ़ोन में भरकर खोलूँ? हरा कॉल बटन आप दबाइए।",           // needs native check
            "${w.te} నంబర్, చివర $d, ఫోన్‌లో నింపి తెరవమంటారా? ఆకుపచ్చ కాల్ బటన్ మీరు నొక్కండి.")            // needs native check
        else Tri("I don't have ${w.en}'s number saved. Shall I open your contacts so you can find them?",
            "मेरे पास ${w.hi} का नंबर नहीं है। क्या मैं आपके कॉन्टैक्ट खोलूँ, ताकि आप उन्हें ढूँढें?",          // needs native check
            "${w.te} నంబర్ నా దగ్గర లేదు. వెతకడానికి మీ కాంటాక్ట్స్ తెరవమంటారా?")                              // needs native check
        return CallPlan(c, found, lines, say)
    }

    fun dialed(c: Callee): Tri = who(c).let { w -> Tri("The number of ${w.en} is ready. Press the green button to call.",
        "${w.hi} का नंबर तैयार है। कॉल के लिए हरा बटन दबाइए।", "${w.te} నంబర్ సిద్ధంగా ఉంది. కాల్ చేయడానికి ఆకుపచ్చ బటన్ నొక్కండి.") }  // needs native check

    val CONTACTS_OPEN = Tri("Your contacts are open. Tap the name, then the phone button.",
        "आपके कॉन्टैक्ट खुल गए। नाम दबाइए, फिर फ़ोन का बटन।", "మీ కాంటాక్ట్స్ తెరిచాను. పేరు నొక్కి, తర్వాత ఫోన్ బటన్ నొక్కండి.")   // needs native check

    /**
     * A contact whose name fits: the spoken name inside the contact's name, or a
     * relation word in it ("Ravi Son", "Beta", "Amma"). Exact name first, then the shortest.
     */
    fun bestContact(c: Callee, contacts: List<Pair<String, String>>, relationWords: List<String>): Pair<String, String>? {
        fun has(hay: String, needle: String) = hay.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).any { it == needle.lowercase() }
        val byName = c.name?.let { n -> contacts.filter { has(it.first, n) } }.orEmpty()
        val pool = byName.ifEmpty { if (c.relation != null) contacts.filter { (name, _) -> relationWords.any { has(name, it) } } else emptyList() }
        return pool.sortedWith(compareBy({ !it.first.equals(c.name ?: "", ignoreCase = true) }, { it.first.length })).firstOrNull()
    }

    /** A number fit to dial: digits, with at most one leading +, 6 to 15 digits. */
    fun clean(number: String): String? {
        val t = number.trim()
        val plus = t.startsWith("+")
        val d = t.filter { it.isDigit() }
        return if (d.length in 6..15) (if (plus) "+" else "") + d else null
    }
}

// ---------------------------------------------------------------- today's calendar

/** One instance of the day, as CalendarContract.Instances gives it, in the phone's zone. */
data class DayEvent(val title: String, val begin: LocalDateTime, val allDay: Boolean)

object TodayCalendar {
    const val MAX_READ = 5

    fun date(slots: Map<String, String>, today: LocalDate): LocalDate =
        if (slots["day"]?.trim()?.uppercase() == "TOMORROW") today.plusDays(1) else today

    private fun dayWord(d: LocalDate, today: LocalDate) = if (d == today) Tri("today", "आज", "ఈరోజు") else Tri("tomorrow", "कल", "రేపు")

    val NEED_PERMISSION = Tri("I may not read your calendar yet. Shall I open the page where you can allow it?",
        "मुझे अभी आपका कैलेंडर पढ़ने की अनुमति नहीं है। क्या मैं वह पेज खोलूँ जहाँ आप अनुमति दे सकें?",     // needs native check
        "మీ క్యాలెండర్ చదవడానికి నాకు ఇంకా అనుమతి లేదు. అనుమతి ఇచ్చే పేజీ తెరవమంటారా?")                   // needs native check

    /**
     * fault true means there is something to read (asked first, because it is
     * read out loud) or a permission to ask for; an empty day just says so.
     */
    fun decide(events: List<DayEvent>?, day: LocalDate, today: LocalDate): Triple<Boolean, List<String>, Tri> {
        val dw = dayWord(day, today)
        if (events == null) return Triple(true, listOf("Calendar for $day: READ_CALENDAR not granted (optional)",
            "Plan: open Bharosa's app page to allow Calendar"), NEED_PERMISSION)
        val n = events.size
        val lines = listOf("Calendar for $day: $n event(s) in CalendarContract.Instances")
        if (n == 0) return Triple(false, lines, Tri("Nothing is on your calendar ${dw.en}.", "${dw.hi} आपके कैलेंडर में कुछ नहीं है।",   // needs native check
            "${dw.te} మీ క్యాలెండర్‌లో ఏమీ లేదు."))                                                                                     // needs native check
        return Triple(true, lines, Tri("You have $n ${if (n == 1) "thing" else "things"} on your calendar ${dw.en}. Shall I read ${if (n == 1) "it" else "them"} out?",
            "${dw.hi} आपके कैलेंडर में $n काम हैं। क्या मैं पढ़कर सुनाऊँ?",                    // needs native check
            "${dw.te} మీ క్యాలెండర్‌లో $n పనులు ఉన్నాయి. చదివి వినిపించమంటారా?"))              // needs native check
    }

    /** "At 10:00 in the morning, eye doctor. All day: Diwali. And 2 more." */
    fun summary(events: List<DayEvent>): Tri {
        val sorted = events.sortedWith(compareBy({ !it.allDay }, { it.begin }))
        val read = sorted.take(MAX_READ)
        fun line(e: DayEvent, tag: String): String {
            if (e.allDay) return when (tag) { "hi" -> "पूरा दिन: ${e.title}।"; "te" -> "రోజంతా: ${e.title}."; else -> "All day: ${e.title}." }
            val t = Spoken.time(e.begin.hour, e.begin.minute)
            return when (tag) { "hi" -> "${t.hi}, ${e.title}।"; "te" -> "${t.te}, ${e.title}."; else -> "At ${t.en}, ${e.title}." }
        }
        val more = sorted.size - read.size
        fun all(tag: String) = read.joinToString(" ") { line(it, tag) } + if (more > 0) when (tag) {
            "hi" -> " और $more और।"; "te" -> " ఇంకా $more ఉన్నాయి."; else -> " And $more more." } else ""
        return Tri(all("en"), all("hi"), all("te"))   // needs native check (hi, te)
    }
}
