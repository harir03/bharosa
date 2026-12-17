package app.bharosa.core

import app.bharosa.core.RecipeId.CALENDAR_ADD
import app.bharosa.core.RecipeId.SET_ALARM
import app.bharosa.core.match.Slots
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Matcher builder, review should-fix 2: a part-of-day word belongs to the
 * time number nearest it, not to every number in the sentence.
 * Hindi and Telugu sentences: // needs native check
 */
class PartOfDayTest {
    private fun t(s: String) = Slots.time(Matcher.normalize(s))
    private fun all(s: String) = Matcher.matchAll(s)
    private fun hm(m: Match) = m.slots["hour"] to m.slots["minute"]

    @Test fun morningAlarmIsNotMadeEveningByALaterWord() {
        // Review probes.
        assertEquals(7 to 0, t("subah 7 baje alarm lagao raat 8 baje dawai"))
        assertEquals(6 to 0, t("ఉదయం 6 కి అలారం పెట్టు శుక్రవారం సాయంత్రం డాక్టర్ అపాయింట్మెంట్"))
        assertEquals(6 to 0, t("alarm at 6 tomorrow morning add my eye doctor on friday evening"))
        assertEquals(7 to 0, t("सुबह 7 बजे अलार्म लगाओ रात 8 बजे दवाई"))
    }

    @Test fun reviewProbesThroughMatchAll() {
        val hi = all("subah 7 baje alarm lagao raat 8 baje dawai")
        assertEquals(SET_ALARM, hi[0].recipe); assertEquals("7" to "0", hm(hi[0]))

        val te = all("ఉదయం 6 కి అలారం పెట్టు శుక్రవారం సాయంత్రం డాక్టర్ అపాయింట్మెంట్")
        assertEquals(listOf(SET_ALARM, CALENDAR_ADD), te.map { it.recipe })
        assertEquals("6" to "0", hm(te[0]))
        assertEquals("FRIDAY", te[1].slots["day"])

        val en = all("alarm at 6 tomorrow morning add my eye doctor on friday evening")
        assertEquals(listOf(SET_ALARM, CALENDAR_ADD), en.map { it.recipe })
        assertEquals("6" to "0", hm(en[0]))
    }

    @Test fun eachPartKeepsItsOwnTime() {
        val ms = all("subah 7 baje alarm lagao shukravar ko doctor ka appointment raat 8 baje")
        assertEquals(listOf(SET_ALARM, CALENDAR_ADD), ms.map { it.recipe })
        assertEquals("7" to "0", hm(ms[0]))
        assertEquals("20" to "0", hm(ms[1]))
        assertEquals("FRIDAY", ms[1].slots["day"])

        // Calendar spoken first, no joining word: the alarm still takes the time beside "alarm".
        val rev = all("friday doctor appointment at 10 am alarm at 6 pm")
        assertEquals(listOf(CALENDAR_ADD, SET_ALARM), rev.map { it.recipe })
        assertEquals("10" to "0", hm(rev[0])); assertEquals("18" to "0", hm(rev[1]))
    }

    @Test fun oneNumberStillTakesItsPartOfDay() {
        assertEquals(19 to 0, t("alarm at 7 in the evening"))
        assertEquals(20 to 0, t("raat 8 baje dawai"))
        assertEquals(20 to 0, t("రాత్రి 8 గంటలకు మాత్ర"))
        assertEquals(21 to 0, t("tonight at 9 pm"))
        assertEquals(0 to 0, t("alarm at 12 at night"))
        assertEquals(12 to 0, t("alarm at 12 pm"))
        assertEquals(6 to 0, t("subah 6 baje uthana"))
        assertEquals(18 to 0, t("शाम 6 बजे अलार्म"))
    }

    @Test fun suffixOnTheNumberWins() {
        assertEquals(20 to 0, t("8pm alarm subah wali nahi"))
        assertEquals(7 to 0, t("alarm 7am, dinner in the evening"))
    }
}
