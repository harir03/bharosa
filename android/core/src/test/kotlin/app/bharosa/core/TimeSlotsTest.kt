package app.bharosa.core

import app.bharosa.core.match.Slots
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Matcher builder: which number is the hour, night hours, and relative times. */
class TimeAndDaySlotsTest {
    private fun t(s: String) = Slots.time(Matcher.normalize(s))
    private fun inMin(s: String) = Slots.inMinutes(Matcher.normalize(s))

    @Test fun theNumberBesideATimeWordIsTheHour() {
        assertEquals(20 to 0, t("take 2 tablets at 8 pm"))
        assertEquals(20 to 0, t("2 goli raat 8 baje"))
        assertEquals(20 to 0, t("2 మాత్రలు రాత్రి 8 గంటలకు"))
        assertEquals(7 to 30, t("alarm 7:30"))
        assertEquals(7 to 0, t("alarm 7"))
        assertNull(t("take 2 tablets"))
    }

    @Test fun nightHours() {
        assertEquals(0 to 0, t("tonight at 12"))
        assertEquals(2 to 0, t("2 at night"))
        assertEquals(2 to 0, t("रात 2 बजे"))
        assertEquals(22 to 0, t("10 at night"))
        assertEquals(12 to 0, t("12 pm"))
        assertEquals(14 to 0, t("2 in the afternoon"))
    }

    @Test fun relativeTimesAreNotClockHours() {
        for ((s, m) in listOf("remind me in 10 minutes" to 10, "after 2 hours" to 120, "10 मिनट में याद दिलाना" to 10,
            "2 घंटे बाद" to 120, "das minute mein" to 10, "10 నిమిషాల్లో గుర్తు చేయి" to 10, "2 గంటల తర్వాత" to 120,
            "2 gantallo" to 120)) {
            assertNull(t(s), s)
            assertEquals(m, inMin(s), s)
        }
        assertNull(inMin("alarm at 8"))
        val slots = Matcher.match("remind me in 10 minutes")!!.slots
        assertEquals("10", slots["inMinutes"]); assertNull(slots["hour"])
    }
}
