package app.bharosa.core.qa

import app.bharosa.core.Ladder
import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.RecipeId.CALL_FAMILY
import app.bharosa.core.RecipeId.OPEN_APP
import app.bharosa.core.RecipeId.REMINDER
import app.bharosa.core.RecipeId.SET_ALARM
import app.bharosa.core.RecipeId.TIMER
import app.bharosa.core.fix.Reminder
import app.bharosa.core.fix.ReminderWay
import app.bharosa.core.fix.Timer
import app.bharosa.core.voice.StopWords
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tester round 5 (20 Dec): edge cases for the recipes added since edefbba
 * (timer, reminder, open an app, call family, the six new fixes), run through
 * Matcher.read / Ladder.pickAll, the path the app's Flow uses.
 */
class Round5MatcherEdgeTest {
    private val ladder = Ladder.keywordsOnly()
    private fun all(s: String) = ladder.pickAll(s).map { it.recipe }
    private fun refused(s: String) = Matcher.read(s).let { it.matches.isEmpty() && it.refused.isNotEmpty() }
    private fun slots(s: String) = ladder.pickAll(s).single().slots

    // ---- one reminder is one request (bug R5-1) -----------------------------------

    @Test fun aReminderIsOneRequestNotAnAlarmToo() {
        for (s in listOf("Remind me to pay the electricity bill tomorrow at 5 pm", "remind me to call ravi at 12 am",
            "kal shaam 5 baje bijli ka bill bharna yaad dilana", "शाम 6 बजे गैस बुक करना याद दिलाना",
            "రేపు సాయంత్రం 5 కి కరెంట్ బిల్ కట్టమని గుర్తు చేయి", "repu 5 ki bill kattamani gurthu cheyyi")) {
            assertEquals(listOf(REMINDER), all(s), s)
        }
    }

    @Test fun medicineRemindersStayOneAlarm() {
        assertEquals(listOf(SET_ALARM), all("remind me to take my BP tablet at 8 pm"))
        assertEquals(listOf(SET_ALARM), all("remind me every day at 7 to walk"))
    }

    @Test fun twoRealRequestsStillGiveTwo() {
        assertEquals(listOf(SET_ALARM, RecipeId.CALENDAR_ADD), all("Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday"))
    }

    // ---- what to be reminded of, when the time comes first (bug R5-2) ---------------

    @Test fun reminderWhatAfterTheTime() {
        val s = slots("remind me at 12 pm to take my bag")
        assertEquals("take my bag", s["what"]); assertEquals("12", s["hour"])
        assertEquals("gas booking", slots("set a reminder at 4 pm for gas booking")["what"])
        assertEquals(listOf(SET_ALARM), all("remind me at 5"), "no what: a plain alarm")
    }

    @Test fun reminderAtMidnightAndNoonBoundaries() {
        val now = LocalDateTime.of(2026, 12, 20, 23, 50)
        val d = Reminder.plan(mapOf("what" to "call ravi", "hour" to "0", "minute" to "0"), now)
        val p = assertNotNull(d.plan)
        assertEquals(LocalDateTime.of(2026, 12, 21, 0, 0), p.at); assertEquals(ReminderWay.ALARM, p.way)
        val past = Reminder.plan(mapOf("what" to "x", "hour" to "12", "minute" to "0", "day" to "TODAY"), LocalDateTime.of(2026, 12, 20, 13, 0))
        assertNull(past.plan, "12 noon today is already past at 1 pm: ask again")
        val far = Reminder.plan(mapOf("what" to "x", "hour" to "9", "minute" to "0", "day" to "FRIDAY"), LocalDateTime.of(2026, 12, 20, 10, 0))
        assertEquals(ReminderWay.CALENDAR, assertNotNull(far.plan).way, "more than a day off goes to the calendar")
    }

    // ---- timer lengths (bug R5-3) ------------------------------------------------------

    private fun timer(s: String): Int? = Timer.seconds(slots(s))

    @Test fun timerHalvesAndBoundaries() {
        assertEquals(150, timer("timer for 2 and a half minutes"))
        assertEquals(5400, timer("one and a half hours timer"))
        assertEquals(5400, timer("set a timer for 1 hour and a half"))
        assertEquals(5400, timer("dedh ghante ka timer"))
        assertEquals(9000, timer("ढाई घंटे का टाइमर लगाओ"))
        assertEquals(5400, timer("ఒకటిన్నర గంట టైమర్ పెట్టు"))
        assertEquals(1800, timer("aadha ghanta timer"))
        assertEquals(1800, timer("half an hour timer"))
        assertEquals(1800, timer("అర గంట టైమర్ పెట్టు"))
        assertEquals(5400, timer("timer for 90 minutes"))
        assertEquals(5400, timer("timer for 1 hour 30 minutes"))
        assertEquals(600, timer("౧౦ నిమిషాల టైమర్ పెట్టు"), "Telugu digits")
        assertEquals(600, timer("१० मिनट का टाइमर"), "Devanagari digits")
        assertEquals(45, timer("timer 45 sec"))
        assertNull(timer("timer for 0 minutes"), "0 is no length: ask for it")
        assertNull(timer("timer for 25 hours"), "over a day is past ACTION_SET_TIMER's limit: ask again")
    }

    @Test fun timerSpokenBackAtTheEdges() {
        assertEquals("1 hour 30 minutes", Timer.spoken(5400).en)
        assertEquals("24 hours", Timer.spoken(86_400).en)
        assertEquals("1 minute 1 second", Timer.spoken(61).en)
    }

    // ---- negations of the new Do recipes (bug R5-4, R5-5) --------------------------------

    @Test fun dontCallIsARefusalNotTheRingerFix() {
        for (s in listOf("don't call my son", "never call my son", "do not call my daughter", "beta ko phone mat karo",
            "ravi ko phone mat karo", "abbayiki call cheyyaku")) {
            assertTrue(refused(s), "$s: ${Matcher.read(s)}")
            assertFalse(RecipeId.CALLS_SILENT in all(s), s)
        }
    }

    @Test fun dontOpenAnAppIsARefusalNotTheNotificationFix() {
        for (s in listOf("don't open whatsapp", "whatsapp mat kholo", "never open youtube")) {
            assertTrue(refused(s), "$s: ${Matcher.read(s)}")
            assertFalse(RecipeId.APP_NOTIFICATIONS in all(s), s)
        }
        assertEquals(listOf(OPEN_APP), all("open whatsapp"))
    }

    @Test fun otherNewDoRefusals() {
        for (s in listOf("don't start a timer", "timer mat lagao", "don't remind me to pay the bill at 5", "torch on karo, nahi nahi"))
            assertTrue(refused(s), s)
    }

    @Test fun plainRequestsAfterTheNegationFixes() {
        assertEquals(listOf(CALL_FAMILY), all("please call my son"))
        assertEquals(listOf(CALL_FAMILY), all("do call my daughter"))
        assertEquals(listOf(RecipeId.CALLS_SILENT), all("calls don't ring"))
        assertEquals(listOf(RecipeId.CALLS_SILENT), all("I don't hear the phone ring when people call"))
        assertEquals(emptyList(), all("my son is coming on sunday"))
    }

    // ---- relation words for CALL_FAMILY (bug R5-6) ----------------------------------------

    @Test fun relationWordsInEveryForm() {
        val cases = mapOf(
            "call my son" to "son", "beta ko call karo" to "son", "kodukuki call cheyyi" to "son", "koduku ki call cheyyi" to "son",
            "abbayiki phone cheyyi" to "son", "మా అబ్బాయికి కాల్ చేయి" to "son", "కొడుకుకి ఫోన్ చేయి" to "son",
            "call my daughter" to "daughter", "beti ko call karo" to "daughter", "ammayiki phone cheyyi" to "daughter",
            "kuthuruki phone cheyyi" to "daughter", "kuthuriki phone cheyyi" to "daughter",
            "మా కూతురికి ఫోన్ చేయి" to "daughter", "మా అమ్మాయికి కాల్ చేయండి" to "daughter",
            "తమ్ముడికి కాల్ చేయి" to "brother", "మనవడికి ఫోన్ చేయి" to "grandson", "మా అమ్మకు కాల్ చేయి" to "mother",
        )
        for ((s, r) in cases) {
            val m = ladder.pickAll(s)
            assertEquals(listOf(CALL_FAMILY), m.map { it.recipe }, s)
            assertEquals(r, m.single().slots["relation"], s)
            assertNull(m.single().slots["name"], "$s: the relation word is not a name")
        }
    }

    @Test fun pinCodesAndYearsAreNotTimesOrRequests() {
        assertEquals(emptyList(), all("what is my pin code 500032"))
        assertEquals(emptyList(), all("2026"))
        assertEquals(emptyList(), all("call 9876543210"), "a bare number names nobody")
    }

    // ---- the six new fixes in Roman Telugu ---------------------------------------------

    @Test fun newFixesInRomanTelugu() {
        val cases = mapOf(
            "keyboard telugu lo kavali" to RecipeId.KEYBOARD_LANGUAGE, "camera pani cheyyatledu" to RecipeId.CAMERA_BLOCKED,
            "mic pani cheyyatledu" to RecipeId.MIC_BLOCKED, "screen tiragatledu" to RecipeId.ROTATE_STUCK,
            "wifi raavatledu" to RecipeId.WIFI_OFF, "bluetooth connect avvatledu" to RecipeId.BLUETOOTH_AUDIO,
        )
        for ((s, r) in cases) assertEquals(listOf(r), all(s), s)
    }

    // ---- stop words inside real requests ---------------------------------------------------

    @Test fun stopWordsOnlyWhenTheSentenceIsAStop() {
        for (s in listOf("stop", "please stop talking", "bas karo", "ruko ji", "ఆపండి", "aapu", "చాలు", "रहने दो")) assertTrue(StopWords.isStop(s), s)
        for (s in listOf("stop the timer", "torch aapu", "bas stand kahan hai", "calls stop ho gaye", "screen tirugutundi aapu",
            "don't stop", "no stop", "ruk ruk ke awaaz aati hai", "cancel the alarm", "")) assertFalse(StopWords.isStop(s), s)
    }
}
