package app.bharosa.core.fix

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Calendar

/*
 * Do recipes as plain plans: what the intent carries and what Bharosa says
 * back before it creates anything. Slots come from the matcher (or later the
 * model) and are read defensively: a missing or malformed slot falls back to
 * a default or, for an alarm with no hour, to asking for the time.
 */

/** Reading slots that may be missing, blank or malformed. */
object Slots {
    private val CONTROL = Regex("[\\p{Cntrl}]")

    /** An integer slot inside `range`, or null. Accepts " 06 " and "6.0"; rejects "6pm", "-1", "99". */
    fun int(slots: Map<String, String>, key: String, range: IntRange): Int? {
        val raw = slots[key]?.trim() ?: return null
        val n = raw.toIntOrNull() ?: raw.toDoubleOrNull()?.takeIf { it == Math.floor(it) && !it.isInfinite() }?.toInt() ?: return null
        return n.takeIf { it in range }
    }

    /** A free-text slot, trimmed, control characters removed, at most `max` characters; null when blank. */
    fun text(slots: Map<String, String>, key: String, max: Int = 60): String? =
        slots[key]?.replace(CONTROL, " ")?.replace(Regex("\\s+"), " ")?.trim()?.take(max)?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Hour and minute. The hour slot may also hold "18:30" or "6.30". A valid
     * "minute" slot wins over a minute inside the hour slot. Null without a valid hour.
     */
    fun clock(slots: Map<String, String>): Pair<Int, Int>? {
        val raw = slots["hour"]?.trim() ?: return null
        val m = Regex("^(\\d{1,2})(?:[:.](\\d{2}))?$").find(raw)
        val hour = m?.groupValues?.get(1)?.toInt()?.takeIf { it in 0..23 } ?: int(slots, "hour", 0..23) ?: return null
        val inHour = m?.groupValues?.get(2)?.takeIf { it.isNotEmpty() }?.toInt()?.takeIf { it in 0..59 }
        val minute = int(slots, "minute", 0..59) ?: inHour ?: 0
        return hour to minute
    }

    private val DAILY = setOf("daily", "every day", "everyday", "each day", "roz", "rozana", "har din", "prathi roju", "roju")

    /** True when slot "repeat" says every day, in any case. */
    fun daily(slots: Map<String, String>): Boolean =
        slots["repeat"]?.trim()?.lowercase()?.let { it in DAILY } ?: false
}

// ---------------------------------------------------------------- alarm

data class AlarmPlan(
    val hour: Int,
    val minute: Int,
    /** java.util.Calendar.SUNDAY..SATURDAY (1..7), the values AlarmClock.EXTRA_DAYS takes; empty for a one-time alarm. */
    val days: List<Int>,
    /** AlarmClock.EXTRA_MESSAGE */
    val label: String,
    /** The label came from the person (slot "label"), so Bharosa says it back. */
    val labelGiven: Boolean,
    /** AlarmClock.EXTRA_SKIP_UI */
    val skipUi: Boolean = true,
) {
    val daily: Boolean get() = days.size == 7
    val readout: String get() = "Alarm ${Spoken.clock24(hour, minute)}" + (if (daily) " every day" else " once") + ", label '$label'"
}

/** plan is null when there is no hour; `say` then asks for it. */
data class AlarmDecision(val plan: AlarmPlan?, val readout: List<String>, val say: Tri)

object Alarm {
    const val DEFAULT_LABEL = "Bharosa"
    /** Calendar.SUNDAY..Calendar.SATURDAY. */
    val ALL_DAYS: List<Int> = listOf(Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
        Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY)

    val ASK_TIME = Tri("Please say the time too, like 'alarm at 6'.",
        "समय भी बोलिए, जैसे 'सुबह 6 बजे अलार्म'।", "సమయం కూడా చెప్పండి, ఉదాహరణకు 'ఉదయం 6కి అలారం'.")

    fun plan(slots: Map<String, String>): AlarmDecision {
        val (h, m) = Slots.clock(slots)
            ?: return AlarmDecision(null, listOf("Task: alarm; no valid hour in slots ${slots["hour"] ?: "(none)"}; asking for the time"), ASK_TIME)
        val label = Slots.text(slots, "label", 40)
        val p = AlarmPlan(h, m, if (Slots.daily(slots)) ALL_DAYS else emptyList(), label ?: DEFAULT_LABEL, label != null)
        return AlarmDecision(p, listOf("Task: " + p.readout), ask(p))
    }

    /** The read-back before the yes (setting an alarm creates something). */
    fun ask(p: AlarmPlan): Tri {
        val t = Spoken.time(p.hour, p.minute)
        val l = if (p.labelGiven) p.label else null
        return Tri(
            "Shall I set an alarm for ${t.en}" + (if (p.daily) " every day" else "") + (l?.let { ", for $it" } ?: "") + "?",
            "क्या मैं " + (if (p.daily) "हर दिन " else "") + t.hi + " का अलार्म लगा दूँ" + (l?.let { ", $it के लिए" } ?: "") + "?",   // needs native check
            (if (p.daily) "ప్రతి రోజు " else "") + t.te + " " + (l?.let { "$it కోసం " } ?: "") + "అలారం పెట్టమంటారా?",             // needs native check
        )
    }

    fun done(p: AlarmPlan): Tri {
        val t = Spoken.time(p.hour, p.minute)
        return Tri("Alarm set for ${t.en}" + (if (p.daily) " every day" else "") + ".",
            (if (p.daily) "हर दिन " else "") + t.hi + " का अलार्म लग गया।",          // needs native check
            (if (p.daily) "ప్రతి రోజు " else "") + t.te + " అలారం పెట్టాను.")           // needs native check
    }

    /** No public API deletes an alarm, so undo opens the clock app's alarm list. */
    val UNDO_BY_HAND = Tri("Here is the alarm list. To remove the new alarm, press and hold it, then delete it.",
        "यह अलार्म की सूची है। नया अलार्म हटाने के लिए उसे दबाकर रखिए, फिर डिलीट कीजिए।",       // needs native check
        "ఇది అలారం లిస్ట్. కొత్త అలారం తీసేయడానికి దాన్ని నొక్కి పట్టుకుని, డిలీట్ చేయండి.")      // needs native check

    /** Next time h:m rings from `now`: today if still ahead (to the minute), else tomorrow. */
    fun nextRing(now: LocalDateTime, hour: Int, minute: Int): LocalDateTime {
        val today = now.toLocalDate().atTime(hour, minute)
        return if (today.isAfter(now.truncatedTo(ChronoUnit.MINUTES))) today else today.plusDays(1)
    }

    /**
     * Verify through AlarmManager.getNextAlarmClock(), the one public read of
     * alarms: it shows only the soonest alarm of any app. PASS when it is ours,
     * CANNOT READ when another alarm rings first, FAIL when there is none or
     * it is later than ours (the clock app did not set it).
     */
    fun verify(p: AlarmPlan, now: LocalDateTime, nextAlarm: LocalDateTime?): Verdict {
        val want = nextRing(now, p.hour, p.minute)
        val got = nextAlarm?.truncatedTo(ChronoUnit.MINUTES)
        val (r, detail) = when {
            got == null -> Result.FAIL to "no alarm set on the phone; expected $want"
            got == want -> Result.PASS to "next alarm $got"
            got.isBefore(want) -> Result.CANNOT_READ to "another alarm rings first at $got; expected $want"
            else -> Result.FAIL to "next alarm $got, expected $want"
        }
        return Verdict(r, listOf(Common.verifyLine(r, detail)), when (r) {
            Result.PASS -> done(p)
            Result.FAIL -> Tri("I could not find the alarm. Please check the clock app.",
                "मुझे अलार्म नहीं मिला। कृपया घड़ी ऐप देखिए।",            // needs native check
                "నాకు అలారం కనిపించలేదు. దయచేసి క్లాక్ యాప్ చూడండి.")       // needs native check
            Result.CANNOT_READ -> Tri("I sent the alarm to the clock app. Another alarm rings before it.",
                "मैंने अलार्म घड़ी ऐप को भेज दिया। उससे पहले एक और अलार्म बजेगा।",   // needs native check
                "అలారం క్లాక్ యాప్‌కి పంపాను. దానికంటే ముందు ఇంకో అలారం మోగుతుంది.")  // needs native check
        })
    }
}

// ---------------------------------------------------------------- calendar

data class EventPlan(
    /** CalendarContract.Events.TITLE */
    val title: String,
    val begin: LocalDateTime,
    val end: LocalDateTime,
    /** "day" came from the person; otherwise it is tomorrow by default. */
    val dayGiven: Boolean,
) {
    /** CalendarContract.EXTRA_EVENT_BEGIN_TIME / EXTRA_EVENT_END_TIME in the phone's time zone. */
    fun beginMillis(zone: ZoneId): Long = begin.atZone(zone).toInstant().toEpochMilli()
    fun endMillis(zone: ZoneId): Long = end.atZone(zone).toInstant().toEpochMilli()
    val readout: String get() = "Event '$title' ${begin.toLocalDate()} (${begin.dayOfWeek}) " +
        "${Spoken.clock24(begin.hour, begin.minute)}-${Spoken.clock24(end.hour, end.minute)}" +
        if (dayGiven) "" else " (no day heard: tomorrow)"
}

/** One calendar instance as CalendarContract.Instances gives it. */
data class CalEvent(val title: String, val beginMillis: Long)

data class EventDecision(val plan: EventPlan, val readout: List<String>, val say: Tri)

/**
 * CALENDAR_ADD. Date rule, decided for Round 2:
 * - slot "day" MONDAY..SUNDAY means the next such day strictly after today.
 *   Said on a Friday, "on Friday" means next week's Friday (7 days on),
 *   because a person who means today says "today". The read-back says the
 *   full date ("Friday, 25 December"), so a wrong guess is caught before the yes.
 * - "TODAY" and "TOMORROW" are accepted too. Today stays today even if the hour has passed.
 * - no day: tomorrow.
 * - no hour: 10:00. The event lasts one hour.
 */
object Event {
    const val DEFAULT_TITLE = "Doctor's visit"
    const val DEFAULT_HOUR = 10
    const val LENGTH_MINUTES = 60L

    private sealed class DaySpec { data class Week(val d: DayOfWeek) : DaySpec(); object Today : DaySpec(); object Tomorrow : DaySpec() }

    private fun day(raw: String?): DaySpec? {
        val s = raw?.trim()?.uppercase() ?: return null
        if (s == "TODAY") return DaySpec.Today
        if (s == "TOMORROW") return DaySpec.Tomorrow
        DayOfWeek.entries.firstOrNull { it.name == s || (s.length >= 3 && it.name.startsWith(s)) }?.let { return DaySpec.Week(it) }
        return null
    }

    /** Next `d` strictly after `today` (1 to 7 days on). */
    fun nextDate(today: LocalDate, d: DayOfWeek): LocalDate {
        val diff = (d.value - today.dayOfWeek.value + 7) % 7
        return today.plusDays(if (diff == 0) 7L else diff.toLong())
    }

    fun plan(slots: Map<String, String>, now: LocalDateTime): EventDecision {
        val today = now.toLocalDate()
        val spec = day(slots["day"])
        val date = when (spec) {
            is DaySpec.Week -> nextDate(today, spec.d)
            DaySpec.Today -> today
            DaySpec.Tomorrow, null -> today.plusDays(1)
        }
        val (h, m) = Slots.clock(slots) ?: (DEFAULT_HOUR to 0)
        val begin = date.atTime(h, m)
        val p = EventPlan(Slots.text(slots, "title") ?: DEFAULT_TITLE, begin, begin.plusMinutes(LENGTH_MINUTES), spec != null)
        return EventDecision(p, listOf("Task: " + p.readout), ask(p))
    }

    fun ask(p: EventPlan): Tri {
        val d = Spoken.date(p.begin.toLocalDate())
        val t = Spoken.time(p.begin.hour, p.begin.minute)
        return Tri("Shall I add ${p.title} to the calendar on ${d.en}, at ${t.en}?",
            "क्या मैं ${d.hi} को ${t.hi} ${p.title} कैलेंडर में जोड़ दूँ?",          // needs native check
            "${d.te} ${t.te} ${p.title} క్యాలెండర్‌లో చేర్చమంటారా?")               // needs native check
    }

    /** Window either side of the planned start in which a saved event counts as this one (calendar apps round to the minute). */
    const val MATCH_MS = 60_000L

    /**
     * Read back after the person returns from the calendar app.
     * `found` is what CalendarContract.Instances holds within MATCH_MS of the
     * planned start, or null when Bharosa may not read the calendar
     * (READ_CALENDAR is optional and asked only on the first-run screen).
     * PASS needs an event at that start whose title holds the planned title
     * (case ignored), because the person may have edited it.
     */
    fun verify(p: EventPlan, zone: ZoneId, found: List<CalEvent>?): Verdict {
        if (found == null) return Verdict(Result.CANNOT_READ,
            listOf(Common.verifyLine(Result.CANNOT_READ, "no READ_CALENDAR permission; '${p.title}' is saved only when the person taps Save")),
            guide(p))
        val at = p.beginMillis(zone)
        val near = found.filter { kotlin.math.abs(it.beginMillis - at) <= MATCH_MS }
        val hit = near.firstOrNull {
            it.title.contains(p.title, ignoreCase = true) ||
                (it.title.isNotBlank() && p.title.contains(it.title.trim(), ignoreCase = true))
        }
        return if (hit != null) Verdict(Result.PASS,
            listOf(Common.verifyLine(Result.PASS, "event '${hit.title}' found in CalendarContract at ${p.begin.toLocalDate()} ${Spoken.clock24(p.begin.hour, p.begin.minute)}")),
            SAVED(p))
        else Verdict(Result.FAIL,
            listOf(Common.verifyLine(Result.FAIL, "no event '${p.title}' at ${p.begin.toLocalDate()} ${Spoken.clock24(p.begin.hour, p.begin.minute)}" +
                if (near.isEmpty()) "" else " (${near.size} other event(s) then)")),
            NOT_SAVED(p))
    }

    /** Old read-back with no calendar access. */
    fun verify(p: EventPlan): Verdict = verify(p, ZoneId.systemDefault(), null)

    fun SAVED(p: EventPlan) = Tri("${p.title} is in your calendar.",
        "${p.title} आपके कैलेंडर में है।",                                       // needs native check
        "${p.title} మీ క్యాలెండర్‌లో ఉంది.")                                      // needs native check

    fun NOT_SAVED(p: EventPlan) = Tri("I don't see ${p.title} in the calendar yet. Open the calendar and tap Save.",
        "${p.title} अभी कैलेंडर में नहीं दिख रहा। कैलेंडर खोलकर सेव दबाइए।",          // needs native check
        "${p.title} ఇంకా క్యాలెండర్‌లో కనిపించలేదు. క్యాలెండర్ తెరిచి సేవ్ నొక్కండి.")   // needs native check

    /** Said once the calendar app shows the filled-in event. */
    fun guide(p: EventPlan) = Tri("The calendar is open with ${p.title} filled in. Tap Save.",
        "कैलेंडर खुल गया है, ${p.title} भरा हुआ है। सेव दबाइए।",                 // needs native check
        "క్యాలెండర్ తెరిచాను, ${p.title} నింపి ఉంది. సేవ్ నొక్కండి.")              // needs native check
}

// ---------------------------------------------------------------- route

data class RoutePlan(val query: String, val isHospital: Boolean) {
    private val q: String get() = java.net.URLEncoder.encode(query, "UTF-8").replace("+", "%20")
    /** First choice: any maps app (ACTION_VIEW). */
    val geoUri: String get() = "geo:0,0?q=$q"
    /** Second: Google Maps turn-by-turn (ACTION_VIEW, package com.google.android.apps.maps). */
    val navigationUri: String get() = "google.navigation:q=$q"
    /** Last: a maps search in whatever opens https links. */
    val webUri: String get() = "https://www.google.com/maps/search/?api=1&query=$q"
}

object Route {
    const val DEFAULT = "hospital"
    /** Words for hospital in the three languages; any of them becomes the query "hospital", which maps apps search reliably. */
    private val HOSPITAL = listOf("hospital", "hospitals", "अस्पताल", "हॉस्पिटल", "aspatal", "haspatal", "dawakhana", "दवाखाना",
        "ఆసుపత్రి", "హాస్పిటల్", "aasupatri", "asupatri", "davakhana")

    fun plan(slots: Map<String, String>): RoutePlan {
        val raw = Slots.text(slots, "destination", 80) ?: DEFAULT
        val lower = raw.lowercase()
        val hosp = lower == DEFAULT || HOSPITAL.any { lower == it || lower == "nearest $it" }
        return RoutePlan(if (hosp) DEFAULT else raw, hosp)
    }

    fun say(p: RoutePlan): Tri = if (p.isHospital) Tri("Opening the way to the nearest hospital on the map.",
        "नक्शे में नज़दीकी अस्पताल का रास्ता खोल रहा हूँ।",             // needs native check
        "మ్యాప్‌లో దగ్గర్లోని ఆసుపత్రికి దారి తెరుస్తున్నాను.")           // needs native check
    else Tri("Opening the way to ${p.query} on the map.",
        "नक्शे में ${p.query} का रास्ता खोल रहा हूँ।",                   // needs native check
        "మ్యాప్‌లో ${p.query}కి దారి తెరుస్తున్నాను.")                    // needs native check

    /** The read-back before the yes: names the place, as the alarm and calendar questions do. */
    fun ask(p: RoutePlan): Tri = if (p.isHospital) Tri("Shall I open the way to the nearest hospital in Maps?",
        "क्या मैं नक्शे में नज़दीकी अस्पताल का रास्ता खोल दूँ?",          // needs native check
        "మ్యాప్‌లో దగ్గర్లోని ఆసుపత్రికి దారి తెరవమంటారా?")              // needs native check
    else Tri("Shall I open the way to ${p.query} in Maps?",
        "क्या मैं नक्शे में ${p.query} का रास्ता खोल दूँ?",                // needs native check
        "మ్యాప్‌లో ${p.query}కి దారి తెరవమంటారా?")                         // needs native check

    val NO_MAPS = Tri("There is no map app on this phone.", "इस फ़ोन पर कोई नक्शा ऐप नहीं है।",   // needs native check
        "ఈ ఫోన్‌లో మ్యాప్ యాప్ లేదు.")                                                       // needs native check
}

// ---------------------------------------------------------------- the Do questions

/**
 * The yes question for the Do recipes whose detect says nothing of its own
 * (review B8: every recipe now waits for a yes, see [Risk]). Each names the
 * result, so the person hears exactly what will change before saying yes.
 * Alarm and calendar ask through their own plans ([Alarm.ask], [Event.ask],
 * spoken by their detect), so they return null here.
 */
object DoAsk {
    val TORCH = Tri("Shall I turn the torch on?",
        "क्या मैं टॉर्च जला दूँ?",                   // needs native check
        "టార్చ్ వేయమంటారా?")                        // needs native check

    /** VolumeUp sets ring, media and call to at least 85% of max; from a silent ring that also changes the ringer mode. */
    val VOLUME = Tri("Shall I turn the ring, media and call volume up to loud? If the phone is on silent, this takes it off silent.",
        "क्या मैं घंटी, गाने और कॉल की आवाज़ तेज़ कर दूँ? फ़ोन साइलेंट पर हो, तो वह साइलेंट से भी हट जाएगा।",     // needs native check
        "రింగ్, మీడియా, కాల్ వాల్యూమ్ గట్టిగా పెంచమంటారా? ఫోన్ సైలెంట్‌లో ఉంటే, సైలెంట్ కూడా తీసేస్తుంది.")      // needs native check

    fun question(id: app.bharosa.core.RecipeId, slots: Map<String, String>): Tri? = when (id) {
        app.bharosa.core.RecipeId.TORCH_ON -> TORCH
        app.bharosa.core.RecipeId.VOLUME_UP -> VOLUME
        app.bharosa.core.RecipeId.NAVIGATE -> Route.ask(Route.plan(slots))
        else -> null
    }
}
