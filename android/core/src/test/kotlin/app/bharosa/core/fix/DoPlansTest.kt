package app.bharosa.core.fix

import app.bharosa.core.RecipeId
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Calendar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DoPlansTest {
    // Thursday 17 December 2026, 9:15 in the morning.
    private val thu = LocalDateTime.of(2026, 12, 17, 9, 15)

    // ---------------------------------------------------------- slots

    @Test fun intSlots() {
        assertEquals(6, Slots.int(mapOf("hour" to " 06 "), "hour", 0..23))
        assertEquals(6, Slots.int(mapOf("hour" to "6.0"), "hour", 0..23))
        assertNull(Slots.int(mapOf("hour" to "6.5"), "hour", 0..23))
        assertNull(Slots.int(mapOf("hour" to "6pm"), "hour", 0..23))
        assertNull(Slots.int(mapOf("hour" to "24"), "hour", 0..23))
        assertNull(Slots.int(mapOf("hour" to "-1"), "hour", 0..23))
        assertNull(Slots.int(mapOf("hour" to ""), "hour", 0..23))
        assertNull(Slots.int(emptyMap(), "hour", 0..23))
    }

    @Test fun clockSlots() {
        assertEquals(6 to 0, Slots.clock(mapOf("hour" to "6")))
        assertEquals(18 to 30, Slots.clock(mapOf("hour" to "18:30")))
        assertEquals(6 to 30, Slots.clock(mapOf("hour" to "6.30")))
        assertEquals(7 to 45, Slots.clock(mapOf("hour" to "7:30", "minute" to "45")))
        assertEquals(7 to 0, Slots.clock(mapOf("hour" to "7", "minute" to "75")))
        assertEquals(7 to 0, Slots.clock(mapOf("hour" to "7", "minute" to "x")))
        assertNull(Slots.clock(mapOf("minute" to "30")))
        assertNull(Slots.clock(mapOf("hour" to "25:00")))
        assertNull(Slots.clock(mapOf("hour" to "abc")))
    }

    @Test fun textSlots() {
        assertEquals("BP tablet", Slots.text(mapOf("label" to "  BP\ttablet \n"), "label"))
        assertNull(Slots.text(mapOf("label" to "   "), "label"))
        assertEquals(40, Slots.text(mapOf("label" to "x".repeat(100)), "label", 40)!!.length)
    }

    @Test fun dailySlot() {
        assertTrue(Slots.daily(mapOf("repeat" to "daily")))
        assertTrue(Slots.daily(mapOf("repeat" to " DAILY ")))
        assertTrue(Slots.daily(mapOf("repeat" to "every day")))
        assertFalse(Slots.daily(mapOf("repeat" to "weekly")))
        assertFalse(Slots.daily(emptyMap()))
    }

    // ---------------------------------------------------------- alarm

    @Test fun dailyAlarmHasAllSevenDaysAndLabel() {
        val d = Alarm.plan(mapOf("hour" to "8", "minute" to "0", "repeat" to "daily", "label" to "BP tablet"))
        val p = assertNotNull(d.plan)
        assertEquals(listOf(Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY), p.days)
        assertEquals((1..7).toList(), p.days)
        assertTrue(p.daily)
        assertEquals("BP tablet", p.label)
        assertTrue(p.skipUi)
        assertEquals("Task: Alarm 08:00 every day, label 'BP tablet'", d.readout.single())
        assertEquals("Shall I set an alarm for 8:00 in the morning every day, for BP tablet?", d.say.en)
        assertTrue(d.say.hi.contains("हर दिन") && d.say.hi.contains("BP tablet"))
        assertTrue(d.say.te.contains("ప్రతి రోజు") && d.say.te.contains("BP tablet"))
    }

    @Test fun oneTimeAlarmHasNoDaysAndDefaultLabel() {
        val p = assertNotNull(Alarm.plan(mapOf("hour" to "18", "minute" to "30")).plan)
        assertTrue(p.days.isEmpty())
        assertEquals(Alarm.DEFAULT_LABEL, p.label)
        assertFalse(p.labelGiven)
        val say = Alarm.ask(p)
        assertEquals("Shall I set an alarm for 6:30 in the evening?", say.en)
        assertFalse(say.en.contains("Bharosa"))
    }

    @Test fun alarmWithoutHourAsksForTime() {
        for (slots in listOf(emptyMap(), mapOf("hour" to ""), mapOf("hour" to "late"), mapOf("minute" to "30"))) {
            val d = Alarm.plan(slots)
            assertNull(d.plan, "$slots")
            assertEquals(Alarm.ASK_TIME, d.say)
        }
    }

    @Test fun nextRing() {
        assertEquals(LocalDateTime.of(2026, 12, 17, 10, 0), Alarm.nextRing(thu, 10, 0))
        assertEquals(LocalDateTime.of(2026, 12, 18, 9, 0), Alarm.nextRing(thu, 9, 0))
        assertEquals(LocalDateTime.of(2026, 12, 18, 9, 15), Alarm.nextRing(thu, 9, 15))  // same minute: tomorrow
        assertEquals(LocalDateTime.of(2027, 1, 1, 6, 0), Alarm.nextRing(LocalDateTime.of(2026, 12, 31, 23, 0), 6, 0))
    }

    @Test fun alarmVerify() {
        val p = Alarm.plan(mapOf("hour" to "8", "repeat" to "daily")).plan!!
        val want = LocalDateTime.of(2026, 12, 18, 8, 0)
        val pass = Alarm.verify(p, thu.withHour(9), want.plusSeconds(0))
        assertEquals(Result.PASS, pass.result)
        assertTrue(pass.readout.single().startsWith("Verify: PASS"))
        assertEquals(Result.FAIL, Alarm.verify(p, thu.withHour(9), null).result)
        assertEquals(Result.CANNOT_READ, Alarm.verify(p, thu.withHour(9), LocalDateTime.of(2026, 12, 18, 6, 0)).result)
        assertEquals(Result.FAIL, Alarm.verify(p, thu.withHour(9), LocalDateTime.of(2026, 12, 18, 9, 0)).result)
    }

    // ---------------------------------------------------------- calendar

    @Test fun nextDateFromEveryWeekday() {
        // From each day of one week to each target: 1 to 7 days on, never today.
        val monday = LocalDate.of(2026, 12, 14)
        for (i in 0..6) {
            val today = monday.plusDays(i.toLong())
            for (d in DayOfWeek.entries) {
                val next = Event.nextDate(today, d)
                assertEquals(d, next.dayOfWeek)
                val gap = java.time.temporal.ChronoUnit.DAYS.between(today, next)
                assertTrue(gap in 1..7, "$today -> $d = $next")
                if (d == today.dayOfWeek) assertEquals(7, gap)
            }
        }
    }

    @Test fun nextFridayFromThursdayAndFromFriday() {
        assertEquals(LocalDate.of(2026, 12, 18), Event.nextDate(LocalDate.of(2026, 12, 17), DayOfWeek.FRIDAY))
        // Documented rule: said on a Friday, "Friday" means next week.
        assertEquals(LocalDate.of(2026, 12, 25), Event.nextDate(LocalDate.of(2026, 12, 18), DayOfWeek.FRIDAY))
        // Across a year end.
        assertEquals(LocalDate.of(2027, 1, 1), Event.nextDate(LocalDate.of(2026, 12, 28), DayOfWeek.FRIDAY))
    }

    @Test fun eyeDoctorOnFriday() {
        val d = Event.plan(mapOf("title" to "Eye doctor", "day" to "FRIDAY"), thu)
        assertEquals("Eye doctor", d.plan.title)
        assertEquals(LocalDateTime.of(2026, 12, 18, 10, 0), d.plan.begin)
        assertEquals(LocalDateTime.of(2026, 12, 18, 11, 0), d.plan.end)
        assertTrue(d.plan.dayGiven)
        assertEquals("Task: Event 'Eye doctor' 2026-12-18 (FRIDAY) 10:00-11:00", d.readout.single())
        assertEquals("Shall I add Eye doctor to the calendar on Friday, 18 December, at 10:00 in the morning?", d.say.en)
        assertTrue(d.say.hi.contains("शुक्रवार, 18 दिसंबर"))
        assertTrue(d.say.te.contains("శుక్రవారం, 18 డిసెంబర్"))
    }

    @Test fun eventSlotsReadDefensively() {
        val d = Event.plan(mapOf("day" to " fri ", "hour" to "16", "minute" to "30"), thu)
        assertEquals(LocalDateTime.of(2026, 12, 18, 16, 30), d.plan.begin)
        assertEquals(Event.DEFAULT_TITLE, d.plan.title)
        // Unknown day word: tomorrow, marked as not heard.
        val u = Event.plan(mapOf("day" to "someday"), thu)
        assertEquals(LocalDateTime.of(2026, 12, 18, 10, 0), u.plan.begin)
        assertFalse(u.plan.dayGiven)
        assertTrue(u.readout.single().endsWith("(no day heard: tomorrow)"))
        // No slots at all (the big-button path): tomorrow at 10.
        assertEquals(LocalDateTime.of(2026, 12, 18, 10, 0), Event.plan(emptyMap(), thu).plan.begin)
        // Today and tomorrow words.
        assertEquals(LocalDate.of(2026, 12, 17), Event.plan(mapOf("day" to "TODAY", "hour" to "8"), thu).plan.begin.toLocalDate())
        assertEquals(LocalDate.of(2026, 12, 18), Event.plan(mapOf("day" to "tomorrow"), thu).plan.begin.toLocalDate())
        // Bad hour falls back to 10:00.
        assertEquals(10, Event.plan(mapOf("day" to "MONDAY", "hour" to "31"), thu).plan.begin.hour)
        assertEquals(LocalDate.of(2026, 12, 21), Event.plan(mapOf("day" to "MONDAY"), thu).plan.begin.toLocalDate())
    }

    @Test fun eventMillisInIndia() {
        val p = Event.plan(mapOf("day" to "FRIDAY"), LocalDateTime.of(2026, 12, 18, 12, 0)).plan  // Friday: next week
        assertEquals(LocalDateTime.of(2026, 12, 25, 10, 0), p.begin)
        assertEquals(1798173000000L, p.beginMillis(ZoneId.of("Asia/Kolkata")))
        assertEquals(1798173000000L + 3_600_000L, p.endMillis(ZoneId.of("Asia/Kolkata")))
    }

    @Test fun eventVerifyCannotReadAndAlarmUndoIsByHand() {
        val p = Event.plan(mapOf("title" to "Eye doctor"), thu).plan
        val v = Event.verify(p)
        assertEquals(Result.CANNOT_READ, v.result)
        assertTrue(v.readout.single().startsWith("Verify: CANNOT READ"))
        assertEquals(Event.guide(p), v.say)
        assertTrue(Event.guide(p).en.contains("Eye doctor"))
        Alarm.UNDO_BY_HAND.all().forEach { assertTrue(it.isNotBlank()) }
    }

    @Test fun eventVerifyFindsSavedEventInCalendar() {
        val z = java.time.ZoneId.of("Asia/Kolkata")
        val p = Event.plan(mapOf("title" to "Eye doctor", "day" to "FRIDAY", "hour" to "17"), thu).plan
        val at = p.beginMillis(z)
        val v = Event.verify(p, z, listOf(CalEvent("Lunch", at), CalEvent("Eye doctor visit", at + 30_000)))
        assertEquals(Result.PASS, v.result)
        assertTrue(v.readout.single().startsWith("Verify: PASS"))
        assertTrue(v.readout.single().contains("found in CalendarContract"))
        assertEquals(Event.SAVED(p), v.say)
    }

    @Test fun eventVerifyFailsWhenNotSavedOrAtAnotherTime() {
        val z = java.time.ZoneId.of("Asia/Kolkata")
        val p = Event.plan(mapOf("title" to "Eye doctor"), thu).plan
        val at = p.beginMillis(z)
        val none = Event.verify(p, z, emptyList())
        assertEquals(Result.FAIL, none.result)
        assertEquals(Event.NOT_SAVED(p), none.say)
        val wrongHour = Event.verify(p, z, listOf(CalEvent("Eye doctor", at + 3_600_000)))
        assertEquals(Result.FAIL, wrongHour.result)
        val otherTitle = Event.verify(p, z, listOf(CalEvent("Team call", at)))
        assertEquals(Result.FAIL, otherTitle.result)
        assertTrue(otherTitle.readout.single().contains("1 other event"))
        val blank = Event.verify(p, z, listOf(CalEvent("", at)))
        assertEquals(Result.FAIL, blank.result)
    }

    @Test fun eventVerifyAcceptsShortenedTitle() {
        val z = java.time.ZoneId.of("Asia/Kolkata")
        val p = Event.plan(mapOf("title" to "Eye doctor"), thu).plan
        assertEquals(Result.PASS, Event.verify(p, z, listOf(CalEvent("eye doctor", p.beginMillis(z)))).result)
        assertEquals(Result.CANNOT_READ, Event.verify(p, z, null).result)
    }

    // ---------------------------------------------------------- route

    @Test fun routeDefaultsToHospital() {
        val p = Route.plan(emptyMap())
        assertEquals("hospital", p.query)
        assertTrue(p.isHospital)
        assertEquals("geo:0,0?q=hospital", p.geoUri)
        assertEquals("google.navigation:q=hospital", p.navigationUri)
        assertEquals("https://www.google.com/maps/search/?api=1&query=hospital", p.webUri)
    }

    @Test fun hospitalWordsInEveryScriptBecomeHospital() {
        for (w in listOf("Hospital", "अस्पताल", "aspatal", "ఆసుపత్రి", "హాస్పిటల్", "nearest hospital", "  hospital ")) {
            val p = Route.plan(mapOf("destination" to w))
            assertEquals("hospital", p.query, w)
            assertTrue(p.isHospital, w)
        }
    }

    @Test fun otherDestinationsAreEncoded() {
        val p = Route.plan(mapOf("destination" to "Apollo Hospital, Jubilee Hills"))
        assertFalse(p.isHospital)
        assertEquals("geo:0,0?q=Apollo%20Hospital%2C%20Jubilee%20Hills", p.geoUri)
        assertTrue(Route.say(p).en.contains("Apollo Hospital, Jubilee Hills"))
        val te = Route.plan(mapOf("destination" to "చార్మినార్"))
        assertTrue(te.geoUri.startsWith("geo:0,0?q=%E0%B0"))
        assertFalse(te.geoUri.contains(" "))
        assertEquals("geo:0,0?q=a%26b%3Dc", Route.plan(mapOf("destination" to "a&b=c")).geoUri)
    }

    // ---------------------------------------------------------- spoken

    @Test fun spokenTimes() {
        assertEquals("12:00 at night", Spoken.time(0, 0).en)
        assertEquals("5:00 in the morning", Spoken.time(5, 0).en)
        assertEquals("12:30 in the afternoon", Spoken.time(12, 30).en)
        assertEquals("7:05 in the evening", Spoken.time(19, 5).en)
        assertEquals("10:00 at night", Spoken.time(22, 0).en)
        assertEquals("सुबह 6:00 बजे", Spoken.time(6, 0).hi)
        assertEquals("ఉదయం 6:00కి", Spoken.time(6, 0).te)
        for (h in 0..23) Spoken.time(h, 0).all().forEach { assertTrue(it.isNotBlank()) }
        for (i in 0..365L) Spoken.date(LocalDate.of(2026, 1, 1).plusDays(i)).all().forEach { assertTrue(it.isNotBlank()) }
    }

    // ---------------------------------------------------------- risk

    /** Review B8: every recipe waits for a yes, the torch, volume up and route too (they ran at once before). */
    @Test fun whichRecipesNeedAYes() {
        for (id in RecipeId.entries) assertTrue(Risk.needsYes(id), "$id")
    }

    /** The torch, volume and route questions name the result in all three languages. */
    @Test fun doQuestionsNameTheResult() {
        assertEquals("Shall I turn the torch on?", DoAsk.question(RecipeId.TORCH_ON, emptyMap())!!.en)
        val v = DoAsk.question(RecipeId.VOLUME_UP, emptyMap())!!
        assertTrue(v.en.startsWith("Shall I turn the ring, media and call volume up to loud?"), v.en)
        assertTrue(v.en.contains("silent"), v.en)
        assertEquals("Shall I open the way to the nearest hospital in Maps?",
            DoAsk.question(RecipeId.NAVIGATE, mapOf("destination" to "hospital"))!!.en)
        assertEquals("Shall I open the way to Charminar in Maps?",
            DoAsk.question(RecipeId.NAVIGATE, mapOf("destination" to "Charminar"))!!.en)
        assertTrue(DoAsk.question(RecipeId.NAVIGATE, emptyMap())!!.en.contains("nearest hospital"))
        for (id in listOf(RecipeId.TORCH_ON, RecipeId.VOLUME_UP, RecipeId.NAVIGATE)) {
            val q = DoAsk.question(id, emptyMap())!!
            for (w in listOf(q.en, q.hi, q.te)) { assertTrue(w.isNotBlank(), "$id"); assertTrue(w.contains('?'), "$id: $w") }
        }
        // Alarm and calendar ask through their own plans.
        assertNull(DoAsk.question(RecipeId.SET_ALARM, emptyMap()))
        assertNull(DoAsk.question(RecipeId.CALENDAR_ADD, emptyMap()))
        for (id in RecipeId.entries.filter { it.kind == RecipeId.Kind.FIX }) assertNull(DoAsk.question(id, emptyMap()), "$id")
    }
}
