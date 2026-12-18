package app.bharosa.core.fix

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import java.time.DayOfWeek

/**
 * Ask only what is missing (video v1 and v2: "What time on Friday?").
 *
 * When a Do request lacks the one detail it cannot guess, Bharosa asks for
 * that detail alone and keeps everything else it heard. Today that is the
 * clock time of an alarm or a calendar entry. The answer is read for a time
 * only ("4", "shaam 5 baje", "సాయంత్రం 4కి"); the day, title and label from
 * the first sentence stay as they were. Asked once per request: a second
 * miss falls back to what the recipe did before (the alarm asks again in
 * its own words, the calendar entry takes 10 in the morning and says so in
 * the yes question).
 */
data class Missing(val slot: String, val question: Tri, val readout: String)

object FollowUp {
    const val TIME = "time"

    fun of(id: RecipeId, slots: Map<String, String>): Missing? {
        if (Slots.clock(slots) != null) return null
        return when (id) {
            RecipeId.SET_ALARM -> Missing(TIME, ALARM_TIME, "Missing: alarm time; asking for the time only")
            RecipeId.CALENDAR_ADD -> {
                val day = slots["day"]?.trim()?.uppercase()
                Missing(TIME, eventTime(day), "Missing: time of the calendar entry" +
                    (day?.let { " on $it" } ?: "") + "; asking for the time only")
            }
            else -> null
        }
    }

    /**
     * The slots with the time from [answer] added, or null when the answer
     * holds no time. Slots already heard are never changed.
     */
    fun fill(id: RecipeId, slots: Map<String, String>, answer: String): Map<String, String>? {
        if (of(id, slots)?.slot != TIME) return null
        val (h, m) = app.bharosa.core.match.Slots.time(Matcher.normalize(answer)) ?: return null
        return LinkedHashMap(slots).apply {
            remove("inMinutes")
            put("hour", h.toString()); put("minute", m.toString())
        }
    }

    val ALARM_TIME = Tri("What time should the alarm ring?",
        "अलार्म कितने बजे बजे?",                    // needs native check
        "అలారం ఎన్ని గంటలకు మోగాలి?")                // needs native check

    fun eventTime(day: String?): Tri {
        val week = day?.let { d -> DayOfWeek.entries.firstOrNull { it.name == d || (d.length >= 3 && it.name.startsWith(d)) } }
        return when {
            week != null -> Spoken.weekday(week).let { w ->
                Tri("What time on ${w.en}?", "${w.hi} को कितने बजे?", "${w.te} ఎన్ని గంటలకు?") }   // needs native check
            day == "TODAY" -> Tri("What time today?", "आज कितने बजे?", "ఈ రోజు ఎన్ని గంటలకు?")        // needs native check
            day == "TOMORROW" -> Tri("What time tomorrow?", "कल कितने बजे?", "రేపు ఎన్ని గంటలకు?")     // needs native check
            else -> Tri("What time?", "कितने बजे?", "ఎన్ని గంటలకు?")                                  // needs native check
        }
    }

    /** Said when the answer had no time in it, before the recipe goes on as it did before. */
    val NOT_CAUGHT = Tri("I didn't catch a time.", "मुझे समय समझ नहीं आया।", "సమయం అర్థం కాలేదు.")  // needs native check
}
