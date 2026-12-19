package app.bharosa.core

import app.bharosa.core.match.Slots
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Matcher builder: "today" and "tomorrow" in the three languages. */
class DaySlotsTest {
    private fun rel(s: String) = Slots.relativeDay(Matcher.normalize(s))

    @Test fun todayAndTomorrow() {
        for (s in listOf("today", "aaj sham", "आज", "ఈరోజు", "ఈ రోజు", "ఇవాళ")) assertEquals("TODAY", rel(s), s)
        for (s in listOf("tomorrow", "kal subah", "कल", "రేపు", "repu")) assertEquals("TOMORROW", rel(s), s)
        for (s in listOf("कलम", "kalyan", "ప్రతి రోజు", "every day")) assertNull(rel(s), s)
        assertEquals("TOMORROW", Matcher.match("kal subah 10 baje doctor ka appointment daal do")!!.slots["day"])
        // A weekday said by name wins over today/tomorrow.
        assertEquals("FRIDAY", Matcher.match("add my eye doctor on Friday, not today")!!.slots["day"])
    }
}
