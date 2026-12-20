package app.bharosa.core

import app.bharosa.core.match.Slots
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SlotsTest {
    private fun n(s: String) = Matcher.normalize(s)
    private fun slots(s: String) = Matcher.match(s)!!.slots

    @Test fun repeatDailyInThreeLanguages() {
        for (s in listOf("every night", "take it daily", "रोज़ सुबह", "रोज रात", "हर रात", "har raat", "roz",
            "ప్రతి రోజు", "రోజూ రాత్రి", "prathi roju")) {
            assertEquals("daily", Slots.repeat(n(s)), s)
        }
        // "రోజులు" (days) and "ఈరోజు" (today) are not "every day"
        assertNull(Slots.repeat(n("రెండు రోజులుగా")))
        assertNull(Slots.repeat(n("ఈరోజు")))
        assertNull(Slots.repeat(n("tonight at 8")))
    }

    @Test fun everyWeekdayInThreeLanguages() {
        val cases = mapOf(
            "MONDAY" to listOf("monday", "सोमवार", "somvar", "సోమవారం", "somavaram"),
            "TUESDAY" to listOf("tuesday", "मंगलवार", "mangalwar", "మంగళవారం", "mangalavaram"),
            "WEDNESDAY" to listOf("wednesday", "बुधवार", "budhwar", "బుధవారం", "budhavaram"),
            "THURSDAY" to listOf("thursday", "गुरुवार", "guruvar", "గురువారం", "guruvaram"),
            "FRIDAY" to listOf("friday", "शुक्रवार", "shukravar", "శుక్రవారం", "sukravaram", "శుక్రవారానికి"),
            "SATURDAY" to listOf("saturday", "शनिवार", "shaniwar", "శనివారం", "sanivaram"),
            "SUNDAY" to listOf("sunday", "रविवार", "itwar", "ఆదివారం", "aadivaram"),
        )
        for ((day, words) in cases) for (w in words) assertEquals(day, Slots.day(n("on $w please")), w)
        assertNull(Slots.day(n("tomorrow morning")))
    }

    @Test fun alarmTimes() {
        assertEquals(20 to 0, Slots.time(n("8 baje raat")))
        assertEquals(20 to 0, Slots.time(n("రాత్రి 8")))
        assertEquals(20 to 0, Slots.time(n("రాత్రి 8కి")))
        assertEquals(6 to 30, Slots.time(n("6:30 am")))
        assertEquals(19 to 0, Slots.time(n("शाम 7 बजे")))
        assertEquals(0 to 0, Slots.time(n("12 am")))
        // number words only beside a time word
        assertEquals(20 to 0, Slots.time(n("रात आठ बजे")))
        assertEquals(20 to 0, Slots.time(n("రాత్రి ఎనిమిది గంటలకు")))
        assertEquals(7 to 0, Slots.time(n("at seven")))
        assertNull(Slots.time(n("torch jala do")))      // "do" is not two
        assertNull(Slots.time(n("ek baat suno")))       // "ek" with no time word
        // Devanagari and Telugu digits
        assertEquals(8 to 0, Slots.time(n("८ बजे")))
        assertEquals(8 to 0, Slots.time(n("౮ గంటలకు")))
        assertNull(Slots.time(n("108 ambulance")))
    }

    @Test fun calendarTitleAndDay() {
        assertEquals(mapOf("day" to "FRIDAY", "title" to "eye doctor"), slots("add my eye doctor on Friday"))
        assertEquals("आँख के डॉक्टर", slots("शुक्रवार को आँख के डॉक्टर का अपॉइंटमेंट")["title"])
        assertEquals("కంటి డాక్టర్", slots("శుక్రవారం కంటి డాక్టర్ అపాయింట్‌మెంట్")["title"])
        assertEquals("doctor", slots("doctor appointment on monday")["title"])
        assertEquals("appointment", slots("put an appointment on tuesday in the calendar")["title"])
        // a calendar item may carry its own time when there is no alarm in the sentence
        val s = slots("dentist appointment on thursday at 11")
        assertEquals("THURSDAY", s["day"]); assertEquals("11", s["hour"])
    }

    @Test fun alarmLabelAndRepeat() {
        val s = slots("Remind me to take my BP tablet at 8 every night")
        assertEquals("20", s["hour"]); assertEquals("0", s["minute"])
        assertEquals("daily", s["repeat"]); assertEquals("bp tablet", s["label"])
        assertEquals("బీపీ మాత్ర", slots("రోజూ రాత్రి 8 కి బీపీ మాత్ర గుర్తు చేయి")["label"])
        assertEquals("शुगर की दवाई", slots("रोज़ सुबह 9 बजे शुगर की दवाई याद दिलाना")["label"])
        assertNull(slots("set an alarm for 6")["repeat"])
    }

    @Test fun navigateDestination() {
        assertEquals("hospital", slots("show me the way to the hospital")["destination"])
        assertEquals("hospital", slots("ఆసుపత్రికి దారి చూపించు")["destination"])
        assertEquals("hospital", slots("take me there")["destination"])   // default
        assertEquals("pharmacy", slots("take me to the medical shop")["destination"])
        assertEquals("temple", slots("मंदिर का रास्ता बताओ")["destination"])
        assertEquals("home", slots("naa intiki daari chupinchu")["destination"])
    }
}

class MakeCallTest {
    @Test fun askingToMakeACallIsNotARingerComplaint() {
        // 20 Dec: asking to call someone is CALL_FAMILY (the dialer opens; the person presses call).
        for (s in listOf("Call my son Ravi", "beta ko call karo", "बेटे को कॉल करो", "మా అబ్బాయికి కాల్ చేయి")) {
            assertEquals(RecipeId.CALL_FAMILY, Matcher.match(s)?.recipe, s)
        }
        // Nobody named: still no recipe, and never the ringer check.
        assertNull(Matcher.match("call lagao"))
        for (s in listOf("calls are not ringing", "nobody can call me, the phone is silent", "కాల్ వస్తే ఫోన్ మోగట్లేదు",
            "my calls don't come")) {
            assertEquals(RecipeId.CALLS_SILENT, Matcher.match(s)?.recipe, s)
        }
    }

    @Test fun hindiWakeUp() {
        val m = Matcher.match("kal subah 7 baje utha dena")!!
        assertEquals(RecipeId.SET_ALARM, m.recipe); assertEquals("7", m.slots["hour"])
    }
}
