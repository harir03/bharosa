package app.bharosa.core.fix

import app.bharosa.core.RecipeId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FollowUpTest {
    @Test fun eventWithoutTimeAsksForTheTimeOnItsDay() {
        val m = assertNotNull(FollowUp.of(RecipeId.CALENDAR_ADD, mapOf("day" to "FRIDAY", "title" to "eye doctor")))
        assertEquals(FollowUp.TIME, m.slot)
        assertEquals("What time on Friday?", m.question.en)
        assertEquals("शुक्रवार को कितने बजे?", m.question.hi)
        assertEquals("శుక్రవారం ఎన్ని గంటలకు?", m.question.te)
    }

    @Test fun todayTomorrowAndNoDay() {
        assertEquals("What time today?", FollowUp.of(RecipeId.CALENDAR_ADD, mapOf("day" to "TODAY"))!!.question.en)
        assertEquals("What time tomorrow?", FollowUp.of(RecipeId.CALENDAR_ADD, mapOf("day" to "TOMORROW"))!!.question.en)
        assertEquals("What time?", FollowUp.of(RecipeId.CALENDAR_ADD, emptyMap())!!.question.en)
    }

    @Test fun alarmWithoutTimeAsks() {
        assertEquals(FollowUp.ALARM_TIME, FollowUp.of(RecipeId.SET_ALARM, mapOf("repeat" to "daily"))!!.question)
        assertEquals(FollowUp.ALARM_TIME, FollowUp.of(RecipeId.SET_ALARM, mapOf("inMinutes" to "10"))!!.question)
    }

    @Test fun nothingMissingNoQuestion() {
        assertNull(FollowUp.of(RecipeId.SET_ALARM, mapOf("hour" to "6", "minute" to "0")))
        assertNull(FollowUp.of(RecipeId.CALENDAR_ADD, mapOf("hour" to "16", "minute" to "0", "day" to "FRIDAY")))
        for (id in RecipeId.entries.filter { it != RecipeId.SET_ALARM && it != RecipeId.CALENDAR_ADD })
            assertNull(FollowUp.of(id, emptyMap()), "$id never asks a follow-up")
    }

    @Test fun answerFillsOnlyTheTimeAndKeepsTheRest() {
        val slots = mapOf("day" to "FRIDAY", "title" to "eye doctor")
        assertEquals(mapOf("day" to "FRIDAY", "title" to "eye doctor", "hour" to "16", "minute" to "0"),
            FollowUp.fill(RecipeId.CALENDAR_ADD, slots, "4 in the evening"))
        assertEquals("17", FollowUp.fill(RecipeId.CALENDAR_ADD, slots, "शाम 5 बजे")!!["hour"])
        assertEquals("16", FollowUp.fill(RecipeId.CALENDAR_ADD, slots, "సాయంత్రం 4కి")!!["hour"])
        assertEquals("10" to "30", FollowUp.fill(RecipeId.CALENDAR_ADD, slots, "10:30")!!.let { it["hour"] to it["minute"] })
        assertEquals("6", FollowUp.fill(RecipeId.SET_ALARM, mapOf("inMinutes" to "10"), "6")!!["hour"])
        assertNull(FollowUp.fill(RecipeId.SET_ALARM, mapOf("inMinutes" to "10"), "6")!!["inMinutes"])
    }

    @Test fun answerWithNoTimeFillsNothing() {
        assertNull(FollowUp.fill(RecipeId.CALENDAR_ADD, mapOf("day" to "FRIDAY"), "I don't know"))
        assertNull(FollowUp.fill(RecipeId.CALENDAR_ADD, mapOf("day" to "FRIDAY"), ""))
        assertNull(FollowUp.fill(RecipeId.CALENDAR_ADD, mapOf("hour" to "9", "minute" to "0"), "4"), "nothing was missing")
        assertNull(FollowUp.fill(RecipeId.TORCH_ON, emptyMap(), "4"))
    }
}
