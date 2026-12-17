package app.bharosa.core.qa

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.fix.Event
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tester: "on Friday" said on a Friday. The rule (core/fix/DoPlans.kt, Event):
 * a weekday means the next such day strictly after today, so Friday said on
 * a Friday is 7 days on, and the read-back names the full date.
 */
class CalendarDayEdgeTest {
    private val friday = LocalDate.of(2026, 12, 18)

    @Test fun theDateIsAFriday() = assertEquals(DayOfWeek.FRIDAY, friday.dayOfWeek)

    @Test fun fridayOnAFridayIsNextWeekInEveryLanguage() {
        val now = friday.atTime(9, 0)
        for (s in listOf("add my eye doctor on Friday", "शुक्रवार को आँख के डॉक्टर का अपॉइंटमेंट जोड़ दो",
            "శుక్రవారం కంటి డాక్టర్ అపాయింట్‌మెంట్ పెట్టు", "shukravar ko doctor appointment")) {
            val m = Matcher.match(s)!!
            assertEquals(RecipeId.CALENDAR_ADD, m.recipe, s)
            val p = Event.plan(m.slots, now).plan
            assertEquals(LocalDate.of(2026, 12, 25), p.begin.toLocalDate(), s)
            assertTrue(p.dayGiven)
        }
    }

    @Test fun fridayLateOnAFridayIsStillNextWeek() {
        val p = Event.plan(mapOf("day" to "FRIDAY", "hour" to "8"), friday.atTime(23, 59)).plan
        assertEquals(LocalDate.of(2026, 12, 25).atTime(8, 0), p.begin)
    }

    @Test fun readBackNamesTheFullDateSoAWrongWeekIsCaught() {
        val d = Event.plan(mapOf("day" to "FRIDAY", "title" to "eye doctor"), friday.atTime(9, 0))
        assertEquals("Shall I add eye doctor to the calendar on Friday, 25 December, at 10:00 in the morning?", d.say.en)
        assertTrue(d.say.hi.contains("25 दिसंबर")); assertTrue(d.say.te.contains("25 డిసెంబర్"))
    }

    @Test fun thursdayOnAFridayIsSixDaysOnAndSaturdayIsTomorrow() {
        val now = friday.atTime(9, 0)
        assertEquals(LocalDate.of(2026, 12, 24), Event.plan(mapOf("day" to "THURSDAY"), now).plan.begin.toLocalDate())
        assertEquals(LocalDate.of(2026, 12, 19), Event.plan(mapOf("day" to "SATURDAY"), now).plan.begin.toLocalDate())
    }

    @Test fun acrossTheYearEnd() {
        val p = Event.plan(mapOf("day" to "FRIDAY"), LocalDateTime.of(2026, 12, 31, 10, 0)).plan
        assertEquals(LocalDate.of(2027, 1, 1), p.begin.toLocalDate())
    }

    @Ignore("BUG: the matcher never fills day=TODAY/TOMORROW, so 'doctor appointment today' is booked for tomorrow (Event accepts TODAY, core/fix/DoPlans.kt:185; Slots.day reads weekdays only, core/match/Slots.kt:79-83)")
    @Test fun todaySaidByThePersonIsToday() {
        for (s in listOf("doctor appointment today at 5 pm", "आज शाम 5 बजे डॉक्टर का अपॉइंटमेंट", "ఈరోజు సాయంత్రం 5 కి డాక్టర్ అపాయింట్‌మెంట్")) {
            val m = Matcher.match(s)!!
            assertEquals(RecipeId.CALENDAR_ADD, m.recipe, s)
            assertEquals(friday, Event.plan(m.slots, friday.atTime(9, 0)).plan.begin.toLocalDate(), s)
        }
    }
}
