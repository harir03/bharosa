package app.bharosa.core.qa

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Tester round 3: today / tomorrow / kal on calendar and alarm requests (e85f835). // needs native check */
class Round3DayTest {

    private fun cal(s: String): Map<String, String> {
        val all = Matcher.matchAll(s)
        assertEquals(listOf(RecipeId.CALENDAR_ADD), all.map { it.recipe }, "\"$s\"")
        return all[0].slots
    }

    @Test fun todayAndTomorrowInThreeLanguages() {
        val cases = mapOf(
            "add doctor tomorrow" to "TOMORROW", "doctor kal 10 baje" to "TOMORROW", "aaj shaam 5 baje doctor" to "TODAY",
            "రేపు ఉదయం 10 గంటలకు డాక్టర్" to "TOMORROW", "doctor today" to "TODAY", "डॉक्टर का अपॉइंटमेंट कल" to "TOMORROW",
            "कल डॉक्टर के पास" to "TOMORROW", "kal doctor ke paas jana hai" to "TOMORROW",
            "doctor appointment tomorrow, not today" to "TOMORROW",
        )
        for ((s, day) in cases) assertEquals(day, cal(s)["day"], s)
    }

    @Test fun timeComesWithTheDay() {
        val s = cal("aaj shaam 5 baje doctor")
        assertEquals("17", s["hour"]); assertEquals("0", s["minute"])
        assertEquals("10", cal("రేపు ఉదయం 10 గంటలకు డాక్టర్")["hour"])
    }

    @Test fun aWeekdayBeatsToday() {
        assertEquals("FRIDAY", cal("doctor on friday, today is busy")["day"])
        assertEquals("FRIDAY", cal("doctor next friday")["day"])
    }

    @Test fun misspeltOrUnknownDayGivesNoDay() {
        // DoPlans then says "(no day heard: tomorrow)" in the question, so the person hears it before the yes.
        assertNull(cal("doctor tomorow")["day"])
        assertNull(cal("doctor parso")["day"])
    }

    /** An alarm has no day slot: "tomorrow" is not read, the clock app rings at the next 06:00. Recorded, not a bug. */
    @Test fun alarmIgnoresTomorrow() {
        for (s in listOf("wake me tomorrow at 6", "kal subah 6 baje utha dena")) {
            val m = Matcher.matchAll(s).single()
            assertEquals(RecipeId.SET_ALARM, m.recipe, s)
            assertEquals("6", m.slots["hour"], s)
            assertNull(m.slots["day"], s)
        }
    }

    /**
     * relativeDay takes the first today/tomorrow word, even when it is the one
     * being corrected: "आज नहीं कल" (not today, tomorrow) is booked TODAY, and
     * "kal nahi parso" / "రేపు కాదు ఎల్లుండి" (not tomorrow, the day after) TOMORROW.
     * The yes question names the day, so the person can still say no.
     */
    @Ignore("BUG: a corrected day is booked: \"आज नहीं कल डॉक्टर\" and \"not today, tomorrow doctor\" give TODAY; \"kal nahi parso\" gives TOMORROW")
    @Test fun aNegatedDayIsNotTheDay() {
        assertEquals("TOMORROW", cal("आज नहीं कल डॉक्टर")["day"])
        assertEquals("TOMORROW", cal("not today, tomorrow doctor")["day"])
        assertNull(cal("eye doctor kal nahi parso")["day"])
        assertNull(cal("రేపు కాదు ఎల్లుండి డాక్టర్")["day"])
    }

    /** Telugu joins case endings and "-ే" (only) onto "today": ఈరోజుకి, ఇవాళే. Whole-token matching misses them. */
    @Ignore("BUG (miss): \"ఈరోజుకి డాక్టర్ అపాయింట్మెంట్\" and \"ఇవాళే డాక్టర్\" give no day (TODAY expected)")
    @Test fun teluguTodayWithASuffixIsToday() {
        assertEquals("TODAY", cal("ఈరోజుకి డాక్టర్ అపాయింట్మెంట్")["day"])
        assertEquals("TODAY", cal("ఇవాళే డాక్టర్")["day"])
    }
}
