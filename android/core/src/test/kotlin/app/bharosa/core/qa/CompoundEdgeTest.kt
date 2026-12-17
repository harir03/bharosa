package app.bharosa.core.qa

import app.bharosa.core.Ladder
import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.RecipeId.CALENDAR_ADD
import app.bharosa.core.RecipeId.SET_ALARM
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tester: compound requests beyond CompoundTest (Roman Telugu, mixed scripts, three parts, Fix + Do). */
class CompoundEdgeTest {
    private fun ids(s: String) = Matcher.matchAll(s).map { it.recipe }

    private fun assertSlide9(s: String, title: String) {
        val ms = Matcher.matchAll(s)
        assertEquals(listOf(SET_ALARM, CALENDAR_ADD), ms.map { it.recipe }, s)
        assertEquals("20", ms[0].slots["hour"], s); assertEquals("daily", ms[0].slots["repeat"], s)
        assertEquals("FRIDAY", ms[1].slots["day"], s); assertEquals(title, ms[1].slots["title"], s)
        assertEquals(null, ms[1].slots["hour"], s)
    }

    @Test fun romanTeluguWithComma() = assertSlide9(
        "prathi roju ratri 8 gantalaku bp mathra gurthu cheyyi, sukravaram kanti doctor appointment pettu", "kanti doctor")

    @Test fun romanTeluguWithInka() = assertSlide9(
        "prathi roju ratri 8 gantalaku bp mathra gurthu cheyyi inka sukravaram kanti doctor appointment pettu", "kanti doctor")

    @Test fun englishWithAlsoAndFullStop() {
        assertSlide9("Remind me to take my BP tablet at 8 every night. Also add my eye doctor on Friday", "eye doctor")
    }

    @Test fun mixedScriptCompound() = assertSlide9(
        "every night 8 pm BP tablet remind me, शुक्रवार को eye doctor appointment", "eye doctor")

    @Test fun threeDoRequestsInOneSentence() {
        assertEquals(listOf(RecipeId.TORCH_ON, RecipeId.VOLUME_UP, SET_ALARM), ids("turn on the torch, volume up and set an alarm at 6"))
        assertEquals(listOf(RecipeId.TORCH_ON, RecipeId.VOLUME_UP), ids("टॉर्च जला दो और आवाज़ बढ़ा दो"))
        assertEquals(listOf(RecipeId.TORCH_ON, RecipeId.VOLUME_UP), ids("టార్చ్ వెయ్యి మరియు వాల్యూమ్ పెంచు"))
    }

    /**
     * The rule changed (review should-fix 3, matcher builder): with a Fix and
     * a Do in separate clauses, both are returned, the Do first and the Fix
     * last. It used to return only CALLS_SILENT and drop the alarm.
     */
    @Test fun fixPlusDoGivesOneRequest() {
        assertEquals(listOf(SET_ALARM, RecipeId.CALLS_SILENT), ids("calls are not ringing and set an alarm at 6"))
    }

    @Test fun ladderGivesTheSameCompoundInEveryLanguage() {
        val ladder = Ladder.keywordsOnly()
        for (s in listOf(
            "Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday",
            "रोज़ रात 8 बजे बीपी की गोली याद दिलाना और शुक्रवार को आँख के डॉक्टर का अपॉइंटमेंट जोड़ दो",
            "ప్రతి రోజు రాత్రి 8 గంటలకు బీపీ మాత్ర గుర్తు చేయి శుక్రవారం కంటి డాక్టర్ ని క్యాలెండర్ లో పెట్టు",
        )) {
            assertEquals(listOf(SET_ALARM, CALENDAR_ADD), ladder.pickAll(s).map { it.recipe }, s)
        }
    }

    @Test fun joinerAloneOrAtTheEdgesIsHarmless() {
        assertEquals(emptyList(), ids("and"))
        assertEquals(emptyList(), ids("और फिर"))
        assertEquals(listOf(RecipeId.TORCH_ON), ids("and turn on the torch and"))
    }
}
