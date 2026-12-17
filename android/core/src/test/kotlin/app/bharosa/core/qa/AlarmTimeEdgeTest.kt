package app.bharosa.core.qa

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.fix.Alarm
import app.bharosa.core.fix.Spoken
import app.bharosa.core.match.Slots
import java.time.LocalDateTime
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Tester: alarm times around midnight and noon, end to end from text to the read-back. */
class AlarmTimeEdgeTest {
    private fun t(s: String) = Slots.time(Matcher.normalize(s))

    private fun alarm(s: String): Pair<Int, Int> {
        val m = Matcher.match(s)
        assertEquals(RecipeId.SET_ALARM, m?.recipe, s)
        val plan = assertNotNull(Alarm.plan(m!!.slots).plan, "no plan for '$s' slots ${m.slots}")
        return plan.hour to plan.minute
    }

    @Test fun midnightNoonAndZeroThirty() {
        assertEquals(0 to 0, alarm("set an alarm at 12 am"))
        assertEquals(12 to 0, alarm("set an alarm at 12 pm"))
        assertEquals(0 to 30, alarm("set an alarm at 0:30"))
        assertEquals(0 to 30, alarm("set an alarm at 12:30 am"))
        assertEquals(12 to 30, alarm("set an alarm at 12:30 pm"))
        assertEquals(0 to 0, alarm("alarm at 12 midnight"))
        assertEquals(23 to 59, alarm("alarm at 23:59"))
        assertEquals(0 to 0, alarm("alarm at 00:00"))
    }

    @Test fun spokenReadBackAroundMidnightAndNoon() {
        assertEquals("12:00 at night", Spoken.time(0, 0).en)
        assertEquals("12:30 at night", Spoken.time(0, 30).en)
        assertEquals("12:00 in the afternoon", Spoken.time(12, 0).en)
        assertEquals("Shall I set an alarm for 12:30 at night?", Alarm.plan(mapOf("hour" to "0", "minute" to "30")).say.en)
        assertEquals("Alarm 00:30 once, label 'Bharosa'", Alarm.plan(mapOf("hour" to "0", "minute" to "30")).plan!!.readout)
    }

    @Test fun outOfRangeTimesAskForTheTime() {
        assertNull(t("alarm at 24:00"))
        assertNull(t("alarm at 7:60"))
        assertNull(t("alarm at 99"))
        for (h in listOf("24", "-1", "6pm", "", " ")) assertNull(Alarm.plan(mapOf("hour" to h)).plan, "hour '$h'")
        assertEquals(Alarm.ASK_TIME, Alarm.plan(mapOf("hour" to "25")).say)
    }

    @Test fun nextRingAroundMidnight() {
        val lateNight = LocalDateTime.of(2026, 12, 17, 23, 59)
        assertEquals(LocalDateTime.of(2026, 12, 18, 0, 30), Alarm.nextRing(lateNight, 0, 30))
        val justAfter = LocalDateTime.of(2026, 12, 18, 0, 15)
        assertEquals(LocalDateTime.of(2026, 12, 18, 0, 30), Alarm.nextRing(justAfter, 0, 30))
        // the same minute has passed: tomorrow
        assertEquals(LocalDateTime.of(2026, 12, 19, 0, 30), Alarm.nextRing(LocalDateTime.of(2026, 12, 18, 0, 30, 10), 0, 30))
    }

    @Ignore("BUG: '12 at night' / 'रात 12 बजे' / 'రాత్రి 12 గంటలకు' give 12:00 (noon), not 00:00: Slots.time only maps 12 to 0 for 'am'/'midnight' (core/match/Slots.kt:197-198)")
    @Test fun twelveAtNightIsMidnight() {
        assertEquals(0 to 0, t("alarm at 12 at night"))
        assertEquals(0 to 0, t("रात 12 बजे अलार्म"))
        assertEquals(0 to 0, t("రాత్రి 12 గంటలకు అలారం"))
    }

    @Ignore("BUG: 'take 2 tablets at 8 pm' gives hour 14: Slots.time takes the first 1-2 digit number in the sentence, not the one after 'at'/'baje' (core/match/Slots.kt:180-182)")
    @Test fun aCountBeforeTheTimeIsNotTheHour() {
        assertEquals(20 to 0, t("remind me to take 2 tablets at 8 pm"))
        assertEquals(20 to 0, t("रात 8 बजे 2 गोली याद दिलाना"))
    }

    @Ignore("BUG: 'remind me in 10 minutes' gives an alarm at 10:00; relative times are not read and the number is taken as the hour (core/match/Slots.kt:180-182)")
    @Test fun relativeTimeIsNotAClockHour() {
        assertNull(t("remind me in 10 minutes"))
    }
}
