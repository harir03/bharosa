package app.bharosa.core.qa

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.match.Slots
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Tester round 3: clock times, part-of-day binding (078087e), relative times
 * and counts, through Slots and Matcher.match. // needs native check
 */
class Round3TimeTest {

    private fun n(s: String) = " " + Matcher.normalize(s) + " "
    private fun time(s: String) = Slots.time(n(s))
    private fun alarm(s: String): Map<String, String> {
        val m = Matcher.match(s)
        assertEquals(RecipeId.SET_ALARM, m?.recipe, "\"$s\"")
        return m!!.slots
    }

    @Test fun partOfDayWordsInThreeLanguages() {
        val cases = mapOf(
            "raat 7 baje" to (19 to 0), "raat 12 baje" to (0 to 0), "raat 1 baje" to (1 to 0),
            "subah 4 baje" to (4 to 0), "sham ko 5 baje" to (17 to 0), "शाम 7 बजे" to (19 to 0),
            "రాత్రి 8 గంటలకు" to (20 to 0), "సాయంత్రం 6 గంటలకు మందు" to (18 to 0), "సాయంత్రం ఆరు గంటలకు" to (18 to 0),
            "ఉదయం 7 గంటలకు అలారం" to (7 to 0), "పొద్దున 5 గంటలకు లేపు" to (5 to 0),
            "8 o'clock at night" to (20 to 0), "at 9 30 at night" to (21 to 30), "tonight at 9" to (21 to 0),
            "9 tonight" to (21 to 0), "at 8 in the evening" to (20 to 0), "6 in the morning" to (6 to 0),
            "evening 6" to (18 to 0), "alarm 10 baje subah" to (10 to 0), "subah das baje alarm" to (10 to 0),
            "8 baje raat ko dawai" to (20 to 0), "raat ko 9 baje dawai yaad dilana" to (21 to 0),
        )
        for ((s, want) in cases) assertEquals(want, time(s), "\"$s\"")
    }

    @Test fun twelveNoonAndMidnight() {
        for (s in listOf("12 noon", "dopahar 12 baje", "12 pm")) assertEquals(12 to 0, time(s), s)
        for (s in listOf("12 am", "at 12 midnight", "raat 12 baje")) assertEquals(0 to 0, time(s), s)
    }

    @Test fun minutesInEveryWritingOfTheTime() {
        for (s in listOf("alarm at 7 30 pm", "7.30 pm alarm", "alarm at 7:30 pm")) assertEquals(19 to 30, time(s), s)
        assertEquals(7 to 0, time("७ बजे"))
        assertEquals(7 to 0, time("౭ గంటలకు"))
    }

    @Test fun twoPartsOfDayInOneSentenceEachBindToTheirOwnNumber() {
        assertEquals(listOf(7 to 0, 21 to 0), Slots.times(n("सुबह 7 बजे अलार्म और रात 9 बजे दवाई")).map { it.hour to it.minute })
        assertEquals(listOf(7 to 0, 20 to 0), Slots.times(n("subah 7 baje alarm lagao raat 8 baje dawai")).map { it.hour to it.minute })
        assertEquals(5 to 0, time("alarm at 5 tomorrow morning and friday evening"))
    }

    @Test fun countsAreNeverTheHour() {
        assertEquals("20", alarm("take 2 tablets at 8 pm")["hour"])
        assertNull(alarm("2 tablet raat ko")["hour"])
        assertEquals("21", alarm("do goli raat 9 baje")["hour"])
        assertEquals("21", alarm("दो गोली रात 9 बजे")["hour"])
        assertEquals("21", alarm("రెండు మాత్రలు రాత్రి 9 గంటలకు")["hour"])
        assertEquals("8", alarm("1 tablet 3 times a day at 8")["hour"])
    }

    @Test fun relativeTimesGiveInMinutesAndNoHour() {
        val cases = mapOf("alarm in 10 minutes" to 10, "दो घंटे बाद याद दिलाना" to 120, "10 నిమిషాల్లో గుర్తు చేయి" to 10,
            "2 గంటల తర్వాత మందు" to 120)
        for ((s, mins) in cases) {
            val slots = alarm(s)
            assertNull(slots["hour"], s)
            assertEquals(mins.toString(), slots["inMinutes"], s)
        }
        for ((s, mins) in mapOf("in 90 minutes" to 90, "ek ghante baad" to 60, "paanch minute mein" to 5, "in 15mins" to 15,
            "after 1 hr" to 60, "రెండు గంటల తర్వాత" to 120)) assertEquals(mins, Slots.inMinutes(n(s)), s)
    }

    @Test fun impossibleClockTimesAreDropped() {
        assertNull(alarm("alarm at 25")["hour"])
        assertNull(alarm("alarm at 7 60")["hour"])
        assertEquals("19", alarm("alarm at 19")["hour"])
    }

    /**
     * Android's speech recognizer in English writes "7 p.m." / "6 a.m.".
     * normalize turns the dots into spaces, so "p" and "m" are two tokens and
     * neither is "pm": the alarm is set for 07:00.
     */
    @Ignore("BUG: \"alarm at 7 p.m.\" (and \"7 p m\") gives 07:00, not 19:00; dotted p.m. is not read")
    @Test fun dottedPmIsEvening() {
        assertEquals("19", alarm("alarm at 7 p.m.")["hour"])
        assertEquals("19", alarm("alarm 7 p m")["hour"])
        assertEquals("21", alarm("remind me at 9 p.m. to take my tablet")["hour"])
    }

    /**
     * "दोपहर" (afternoon) starts with "दो" (two), and numbers() reads an Indic
     * number word as a prefix with up to 3 more characters, so "दोपहर" is
     * taken as the number 2 and owns the part-of-day word; the real "2 बजे"
     * gets no part of day: 02:00 instead of 14:00. Roman "dopahar 2 baje" is fine.
     */
    @Ignore("BUG: \"दोपहर 2 बजे\" gives 02:00, not 14:00: दोपहर is read as the number दो")
    @Test fun devanagariAfternoonIsPm() {
        assertEquals(14 to 0, time("दोपहर 2 बजे"))
        assertEquals("15", alarm("दोपहर 3 बजे दवाई याद दिलाना")["hour"])
    }

    /** Night words add 12 to 4-11, so "raat 4 baje" is 16:00 and "raat 5 baje" 17:00: afternoon, never night. */
    @Ignore("BUG: \"raat 4 baje alarm\" gives 16:00 and \"raat 5 baje dawai\" 17:00; night 4-5 should stay early morning")
    @Test fun earlyNightHoursAreNotAfternoon() {
        assertEquals("4", alarm("raat 4 baje alarm")["hour"])
        assertEquals("5", alarm("raat 5 baje dawai")["hour"])
    }

    /** Roman "do" (two) is left out of number words on purpose, but before a unit of time it can only be two. */
    @Ignore("BUG (miss): \"do ghante baad yaad dilao\" gives no inMinutes (Roman 'do' = 2 before ghante); alarm asks for a time")
    @Test fun romanDoBeforeAUnitIsTwo() {
        assertEquals("120", alarm("do ghante baad yaad dilao")["inMinutes"])
    }
}
