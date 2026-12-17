package app.bharosa.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** Slide 9: one sentence, an alarm and a calendar item. */
class CompoundTest {
    private fun all(s: String) = Matcher.matchAll(s)

    private fun assertSlide9(ms: List<Match>, title: String) {
        assertEquals(listOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD), ms.map { it.recipe })
        val alarm = ms[0].slots
        assertEquals("20", alarm["hour"]); assertEquals("0", alarm["minute"]); assertEquals("daily", alarm["repeat"])
        assertEquals(null, alarm["day"])
        val cal = ms[1].slots
        assertEquals("FRIDAY", cal["day"]); assertEquals(title, cal["title"])
        assertEquals(null, cal["hour"]) // the 8 o'clock belongs to the alarm
    }

    @Test fun englishWithAnd() = assertSlide9(
        all("Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday"), "eye doctor")

    @Test fun teluguWithNoJoinerNoComma() = assertSlide9(
        all("ప్రతి రోజు రాత్రి 8 గంటలకు బీపీ మాత్ర గుర్తు చేయి శుక్రవారం కంటి డాక్టర్ ని క్యాలెండర్ లో పెట్టు"), "కంటి డాక్టర్")

    @Test fun teluguWithComma() = assertSlide9(
        all("ప్రతి రోజు రాత్రి 8 గంటలకు బీపీ మాత్ర గుర్తు చేయి, శుక్రవారం కంటి డాక్టర్ అపాయింట్‌మెంట్ పెట్టు"), "కంటి డాక్టర్")

    @Test fun hinglishWithAur() = assertSlide9(
        all("har raat 8 baje BP ki goli yaad dilana aur shukravar ko aankh ke doctor ka appointment daal do"),
        "aankh ke doctor")

    @Test fun hindiDevanagari() = assertSlide9(
        all("रोज़ रात 8 बजे बीपी की गोली याद दिलाना और शुक्रवार को आँख के डॉक्टर का अपॉइंटमेंट जोड़ दो"),
        "आँख के डॉक्टर")

    @Test fun calendarFirstKeepsSpokenOrder() {
        val ms = all("add my eye doctor on Friday and remind me to take my tablet at 8 every night")
        assertEquals(listOf(RecipeId.CALENDAR_ADD, RecipeId.SET_ALARM), ms.map { it.recipe })
    }

    @Test fun twoAlarmsAreTwoRequests() {
        val ms = all("alarm at 6 and alarm at 8")
        assertEquals(listOf("6", "8"), ms.map { it.slots["hour"] })
    }

    @Test fun matchStillGivesOneAnswer() {
        val m = Matcher.match("Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday")!!
        assertEquals(RecipeId.SET_ALARM, m.recipe)
    }

    @Test fun singleRequestsStaySingle() {
        // a comma inside one request is not two requests
        assertEquals(listOf(RecipeId.TORCH_ON), all("Turn on the torch, it is dark here").map { it.recipe })
        // the same Fix twice is one request
        assertEquals(listOf(RecipeId.CALLS_SILENT), all("phone is not ringing and calls are silent").map { it.recipe })
        // a calendar reminder with no alarm time is one calendar item
        assertEquals(listOf(RecipeId.CALENDAR_ADD), all("remind me about the doctor on Friday").map { it.recipe })
        assertEquals(listOf(RecipeId.CALENDAR_ADD), all("eye doctor appointment at the hospital on Friday").map { it.recipe })
        assertEquals(emptyList(), all("hello and how are you"))
    }
}
