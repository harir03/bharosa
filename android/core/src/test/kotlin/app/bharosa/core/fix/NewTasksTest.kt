package app.bharosa.core.fix

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The five everyday tasks added on 20 Dec: each is read back as a question before anything happens. */
class NewTasksTest {
    private val now = LocalDateTime.of(2026, 12, 20, 9, 0)   // a Sunday

    @Test fun timerLengthFromSlotsAndItsQuestion() {
        val d = Timer.plan(mapOf("minutes" to "10"))
        assertEquals(600, d.plan!!.seconds)
        assertEquals("Shall I start a timer for 10 minutes?", d.say.en)
        assertEquals("1 minute 30 seconds", Timer.spoken(90).en)
        assertEquals("2 hours", Timer.spoken(7200).en)
        assertNull(Timer.plan(emptyMap()).plan); assertEquals(Timer.ASK_LENGTH, Timer.plan(emptyMap()).say)
        assertNull(Timer.seconds(mapOf("minutes" to "2000")))
        assertEquals(45, Timer.seconds(mapOf("seconds" to "45")))
    }

    @Test fun reminderWithinADayIsAnAlarmFurtherIsACalendarEntry() {
        val d = Reminder.plan(mapOf("what" to "pay the electricity bill", "hour" to "17", "minute" to "0", "day" to "TOMORROW"), now)
        val p = d.plan!!
        assertEquals(ReminderWay.CALENDAR, p.way)   // tomorrow 17:00 is 32 hours on
        assertEquals("Shall I remind you to pay the electricity bill tomorrow at 5:00 in the evening, in the calendar?", d.say.en)
        val today = Reminder.plan(mapOf("what" to "call the plumber", "hour" to "16"), now).plan!!
        assertEquals(ReminderWay.ALARM, today.way); assertEquals(LocalDateTime.of(2026, 12, 20, 16, 0), today.at)
        assertEquals("Reminder: call the plumber", today.alarm.label)
        assertEquals("Reminder: call the plumber", today.event.title)
        // No time: ask for it. A time already gone today with "today": ask again.
        assertNull(Reminder.plan(mapOf("what" to "x"), now).plan)
        assertNull(Reminder.plan(mapOf("what" to "x", "hour" to "8", "day" to "TODAY"), now).plan)
        assertEquals(LocalDate.of(2026, 12, 25), Reminder.plan(mapOf("hour" to "10", "day" to "FRIDAY"), now).plan!!.at.toLocalDate())
    }

    @Test fun reminderVerifySaysChecked() {
        val p = Reminder.plan(mapOf("what" to "gas booking", "hour" to "18"), now).plan!!
        val v = Reminder.verify(p, now, LocalDateTime.of(2026, 12, 20, 18, 0), ZoneOffset.UTC, null)
        assertEquals(Result.PASS, v.result); assertTrue(v.say.en.startsWith("I checked"))
        assertEquals(Result.FAIL, Reminder.verify(p, now, null, ZoneOffset.UTC, null).result)
        val cal = Reminder.plan(mapOf("what" to "rent", "hour" to "10", "day" to "FRIDAY"), now).plan!!
        assertEquals(Result.CANNOT_READ, Reminder.verify(cal, now, null, ZoneOffset.UTC, null).result)
        val found = listOf(CalEvent("Reminder: rent", cal.event.beginMillis(ZoneOffset.UTC)))
        assertEquals(Result.PASS, Reminder.verify(cal, now, null, ZoneOffset.UTC, found).result)
    }

    @Test fun openAppAndMoneyAppsAreOnlyOpened() {
        val wa = OpenApp.plan(mapOf("app" to "WhatsApp"))
        assertEquals("WhatsApp", wa.app!!.name); assertFalse(wa.handOver)
        assertEquals("Shall I open WhatsApp?", OpenApp.ask(wa).en)
        val pay = OpenApp.plan(mapOf("app" to "PhonePe"))
        assertTrue(pay.handOver); assertTrue(OpenApp.ask(pay).en.contains("only open it"))
        assertTrue(OpenApp.opened(pay).en.contains("I don't touch money apps"))
        assertNull(OpenApp.plan(mapOf("app" to "Nothing Such")).app)
    }

    @Test fun callFamilyAsksWithTheLastDigitsAndNeverCalls() {
        val son = Callee("son", null)
        val p = CallFamily.plan(son, FoundNumber("+91 98765 43210", "son", "saved family number (son)"), canReadContacts = false)
        assertEquals("Shall I open the phone with your son's number, ending 3210, ready? You press the green call button.", p.say.en)
        assertTrue(p.readout.any { it.contains("ACTION_DIAL") && it.contains("never calls") })
        assertFalse(p.readout.joinToString().contains("98765"), "the full number stays off the readout")
        val none = CallFamily.plan(Callee(null, "Ravi"), null, true)
        assertTrue(none.say.en.startsWith("I don't have Ravi's number"))
        assertTrue(CallFamily.plan(Callee(null, null), null, true).say.en.startsWith("Whom should I call"))
    }

    @Test fun contactMatchingAndNumbers() {
        val contacts = listOf("Ravi Kumar" to "9876543210", "Ravi" to "9000000001", "Beta Suresh" to "9111111111", "Amma" to "9222222222")
        assertEquals("Ravi", CallFamily.bestContact(Callee(null, "ravi"), contacts, emptyList())!!.first)
        assertEquals("Beta Suresh", CallFamily.bestContact(Callee("son", null), contacts, listOf("son", "beta"))!!.first)
        assertEquals("Amma", CallFamily.bestContact(Callee("mother", null), contacts, listOf("mother", "amma"))!!.first)
        assertNull(CallFamily.bestContact(Callee("daughter", null), contacts, listOf("daughter", "beti")))
        assertEquals("+919876543210", CallFamily.clean("+91 98765-43210"))
        assertNull(CallFamily.clean("12")); assertNull(CallFamily.clean("call me"))
        assertEquals("3210", CallFamily.lastDigits("+91 98765 43210"))
    }

    @Test fun todaysCalendarAsksBeforeReadingAloud() {
        val day = now.toLocalDate()
        val evs = listOf(DayEvent("Temple", day.atTime(17, 0), false), DayEvent("Eye doctor", day.atTime(10, 0), false),
            DayEvent("Diwali", day.atStartOfDay(), true))
        val (fault, lines, say) = TodayCalendar.decide(evs, day, day)
        assertTrue(fault); assertTrue(lines.single().contains("3 event"))
        assertEquals("You have 3 things on your calendar today. Shall I read them out?", say.en)
        assertEquals("All day: Diwali. At 10:00 in the morning, Eye doctor. At 5:00 in the evening, Temple.", TodayCalendar.summary(evs).en)
        assertFalse(TodayCalendar.decide(emptyList(), day, day).first)
        val (needs, _, ask) = TodayCalendar.decide(null, day, day)
        assertTrue(needs); assertEquals(TodayCalendar.NEED_PERMISSION, ask)
        val many = (1..7).map { DayEvent("E$it", day.atTime(8 + it, 0), false) }
        assertTrue(TodayCalendar.summary(many).en.endsWith("And 2 more."))
        assertEquals(day.plusDays(1), TodayCalendar.date(mapOf("day" to "TOMORROW"), day))
        assertTrue(TodayCalendar.decide(emptyList(), day.plusDays(1), day).third.en.contains("tomorrow"))
    }

    @Test fun everyTaskLineIsInThreeLanguages() {
        val p = Reminder.plan(mapOf("what" to "rent", "hour" to "18"), now).plan!!
        for (l in listOf(Timer.ASK_LENGTH, Timer.UNDONE, Timer.done(TimerPlan(300)), Reminder.ASK_TIME, Reminder.ask(p, now.toLocalDate()),
            Reminder.done(p, now.toLocalDate()), OpenApp.WHICH, CallFamily.CONTACTS_OPEN, CallFamily.dialed(Callee("daughter", null)),
            TodayCalendar.NEED_PERMISSION, TodayCalendar.summary(listOf(DayEvent("x", now, false))))) {
            assertTrue(l.en.isNotBlank() && l.hi.isNotBlank() && l.te.isNotBlank(), l.toString())
        }
        assertNotNull(CallFamily.relationWords("granddaughter"))
    }
}
