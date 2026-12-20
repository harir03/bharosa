package app.bharosa.core

import app.bharosa.core.RecipeId.*
import app.bharosa.core.match.MoreWords
import app.bharosa.core.model.GemmaReply
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The words added on 20 Dec, and that the older recipes still win where they did. */
class MoreWordsTest {
    private fun id(s: String) = Matcher.match(s)?.recipe
    private fun slots(s: String) = Matcher.match(s)!!.slots

    @Test fun eachNewRecipeInEveryScript() {
        val cases = mapOf(
            "my earphones are not connecting" to BLUETOOTH_AUDIO, "ब्लूटूथ नहीं चल रहा" to BLUETOOTH_AUDIO,
            "bluetooth headphone kaam nahi" to BLUETOOTH_AUDIO, "బ్లూటూత్ పనిచేయట్లేదు" to BLUETOOTH_AUDIO,
            "wifi is not connecting" to WIFI_OFF, "वाई फाई नहीं चल रहा" to WIFI_OFF, "వైఫై రావట్లేదు" to WIFI_OFF,
            "the microphone does not work" to MIC_BLOCKED, "मेरी आवाज़ नहीं जा रही" to MIC_BLOCKED, "మైక్ రావట్లేదు" to MIC_BLOCKED,
            "front camera is black" to CAMERA_BLOCKED, "कैमरा नहीं खुल रहा" to CAMERA_BLOCKED, "కెమెరా రావట్లేదు" to CAMERA_BLOCKED,
            "auto rotate is not working" to ROTATE_STUCK, "screen ghoom nahi rahi" to ROTATE_STUCK, "స్క్రీన్ తిరగట్లేదు" to ROTATE_STUCK,
            "keyboard language is wrong" to KEYBOARD_LANGUAGE, "कीबोर्ड हिंदी में चाहिए" to KEYBOARD_LANGUAGE,
            "కీబోర్డ్ తెలుగులో కావాలి" to KEYBOARD_LANGUAGE,
            "start a timer for 5 minutes" to TIMER, "दस मिनट का टाइमर" to TIMER, "5 నిమిషాల టైమర్ పెట్టు" to TIMER,
            "remind me to call the electrician at 5 in the evening" to REMINDER,
            "open whatsapp" to OPEN_APP, "यूट्यूब खोलो" to OPEN_APP, "వాట్సాప్ తెరువు" to OPEN_APP,
            "call my son" to CALL_FAMILY, "बेटी को फोन लगाओ" to CALL_FAMILY, "కూతురికి కాల్ చేయి" to CALL_FAMILY,
            "what is on my calendar today" to CALENDAR_TODAY, "आज कैलेंडर में क्या है" to CALENDAR_TODAY,
            "ఈరోజు క్యాలెండర్ లో ఏమి ఉంది" to CALENDAR_TODAY,
        )
        for ((s, want) in cases) assertEquals(want, id(s), s)
    }

    @Test fun olderRecipesKeepTheirSentences() {
        assertEquals(SET_ALARM, id("Remind me to take my BP tablet at 8 every night"))
        assertEquals(SET_ALARM, id("remind me in 10 minutes"))
        assertEquals(SET_ALARM, id("don't forget to remind me at 8"))
        assertEquals(SET_ALARM, id("10 मिनट में अलार्म लगा दो"))
        assertEquals(listOf(CALENDAR_ADD), Matcher.matchAll("remind me about the doctor on Friday").map { it.recipe })
        assertEquals(CALENDAR_ADD, id("Add my eye doctor appointment on Friday"))
        assertEquals(DATA_SAVER, id("The internet is not working on my phone"))
        assertEquals(CALLS_SILENT, id("phone does not ring when someone calls"))
        assertEquals(VOLUME_UP, id("phone has low volume"))
        assertEquals(APP_NOTIFICATIONS, id("Notifications from PhonePe are not showing"))
        assertEquals(MESSAGES_LATE, id("My messages only come when I open WhatsApp"))
        assertNull(id("My son is coming home on Sunday"))
        assertNull(id("call lagao"))
        assertEquals(NAVIGATE, id("Show me the way to the hospital"))
    }

    @Test fun callNeedsARequestAndSomeoneToCall() {
        assertEquals(mapOf("relation" to "son", "name" to "ravi"), slots("Call my son Ravi"))
        assertEquals(mapOf("name" to "ravi"), slots("Ravi ko phone karo"))
        assertEquals(mapOf("name" to "రవి"), slots("రవికి కాల్ చేయి"))
        assertEquals("daughter", slots("ammayiki phone cheyyi")["relation"])
        assertEquals("mother", slots("please call amma")["relation"])
        assertNotEquals(CALL_FAMILY, id("I am not getting any sound when my daughter phones me"))
        assertNotEquals(CALL_FAMILY, id("phone is full"))
        assertNotEquals(CALL_FAMILY, id("ఫోన్‌పే నోటిఫికేషన్లు రావట్లేదు"))
        assertNull(id("beta ko call mat karo"))
    }

    @Test fun openOnlyAPlainOpen() {
        assertTrue(MoreWords.plainOpen(Matcher.normalize("please open the camera app")))
        assertFalse(MoreWords.plainOpen(Matcher.normalize("open youtube and search bhajans")))
        assertFalse(MoreWords.plainOpen(Matcher.normalize("open the door")))
        assertNotEquals(OPEN_APP, id("open youtube and search for bhajans"))
        assertNotEquals(OPEN_APP, id("whatsapp band karo"))
        assertEquals(mapOf("app" to "Camera"), slots("open camera"))
        assertEquals("PhonePe", slots("phonepe kholo")["app"])
        assertEquals(OPEN_APP, id("open the calendar"))
    }

    @Test fun timerLength() {
        fun s(t: String) = MoreWords.timerSeconds(Matcher.normalize(t))
        assertEquals(600, s("timer for 10 minutes")); assertEquals(90, s("1 minute 30 seconds"))
        assertEquals(1800, s("half an hour timer")); assertEquals(300, s("पांच मिनट का टाइमर"))
        assertEquals(600, s("పది నిమిషాల టైమర్")); assertEquals(7200, s("2 ghante ka timer")); assertEquals(600, s("10min timer"))
        assertNull(s("timer lagao"))
        assertEquals(mapOf("minutes" to "1", "seconds" to "30"), slots("set a timer for 1 minute 30 seconds"))
        assertNull(id("stop the timer")); assertNull(id("timer mat lagao"))
    }

    @Test fun reminderWhatAndItsTie() {
        fun w(t: String) = MoreWords.reminderWhat(Matcher.normalize(t))
        assertEquals("pay the electricity bill", w("remind me to pay the electricity bill tomorrow at 5"))
        assertEquals("बिजली का बिल भरना", w("कल शाम 5 बजे बिजली का बिल भरना याद दिलाना"))
        assertEquals("కరెంట్ బిల్ కట్టమని", w("రేపు 5 కి కరెంట్ బిల్ కట్టమని గుర్తు చేయి"))
        assertNull(w("remind me at 8"))
        val s = slots("remind me to call the electrician tomorrow at 5 pm")
        assertEquals(mapOf("what" to "call the electrician", "hour" to "17", "minute" to "0", "day" to "TOMORROW"), s)
        assertEquals(SET_ALARM, id("remind me to take my sugar medicine at 9"))
        assertEquals(SET_ALARM, id("remind me to wake up at 6"))
        assertEquals(SET_ALARM, id("remind me to pay rent every day at 9"))
    }

    @Test fun rotateAndKeyboardSlots() {
        assertEquals("still", slots("the screen keeps turning sideways")["want"])
        assertEquals("rotate", slots("screen does not rotate")["want"])
        assertEquals("te", slots("I want to type in Telugu")["lang"])
        assertEquals("hi", slots("कीबोर्ड हिंदी में चाहिए")["lang"])
        assertEquals("WhatsApp", slots("whatsapp camera is black")["app"])
        assertEquals(MIC_BLOCKED, id("people can't hear me on whatsapp"))
        assertEquals(VOLUME_UP, id("I can't hear anything, make it louder"))
    }

    @Test fun todayCalendarNeedsAQuestion() {
        assertEquals("TOMORROW", slots("read my schedule for tomorrow")["day"])
        assertEquals("TODAY", slots("what do i have today")["day"])
        assertNotEquals(CALENDAR_TODAY, id("put my knee doctor visit on Monday in the calendar"))
    }

    @Test fun modelSlotsForTheNewRecipes() {
        val open = GemmaReply.parse("""{"recipe":"OPEN_APP","slots":{"app":"whatsapp"},"confidence":0.9}""")!!
        assertEquals(mapOf("app" to "WhatsApp"), open.slots)
        val t = GemmaReply.parse("""{"recipe":"TIMER","slots":{"minutes":10,"seconds":99999},"confidence":0.9}""")!!
        assertEquals(mapOf("minutes" to "10"), t.slots); assertEquals(listOf("seconds"), t.dropped)
        val c = GemmaReply.parse("""{"recipe":"CALL_FAMILY","slots":{"relation":"Son","name":"Ravi"},"confidence":0.9}""")!!
        assertEquals(mapOf("relation" to "son", "name" to "Ravi"), c.slots)
        val bad = GemmaReply.parse("""{"recipe":"CALL_FAMILY","slots":{"relation":"boss","name":"http://x"},"confidence":0.9}""")!!
        assertTrue(bad.slots.isEmpty())
        val r = GemmaReply.parse("""{"recipe":"ROTATE_STUCK","slots":{"want":"still"},"confidence":0.9}""")!!
        assertEquals("still", r.slots["want"])
        val k = GemmaReply.parse("""{"recipe":"KEYBOARD_LANGUAGE","slots":{"lang":"te-IN"},"confidence":0.9}""")!!
        assertEquals("te", k.slots["lang"])
    }
}
