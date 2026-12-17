package app.bharosa.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MatcherTest {

    private fun recipe(text: String) = Matcher.match(text)?.recipe

    @Test fun englishFixes() {
        assertEquals(RecipeId.CALLS_SILENT, recipe("My phone is not ringing when calls come"))
        assertEquals(RecipeId.APP_NOTIFICATIONS, recipe("WhatsApp messages are not coming"))
        assertEquals(RecipeId.DATA_SAVER, recipe("internet is very slow"))
        assertEquals(RecipeId.TEXT_TOO_SMALL, recipe("I can't read, the text is too small"))
        assertEquals(RecipeId.SCREEN_DIM, recipe("the screen is too dark"))
    }

    @Test fun hindiFixes() {
        assertEquals(RecipeId.CALLS_SILENT, recipe("फोन की घंटी नहीं बज रही"))
        assertEquals(RecipeId.APP_NOTIFICATIONS, recipe("व्हाट्सएप के मैसेज नहीं आ रहे"))
        assertEquals(RecipeId.CALLS_SILENT, recipe("phone ki ghanti nahi baj rahi"))
        assertEquals(RecipeId.TEXT_TOO_SMALL, recipe("अक्षर बहुत छोटे हैं"))
    }

    @Test fun teluguFixes() {
        assertEquals(RecipeId.CALLS_SILENT, recipe("ఫోన్ మోగట్లేదు"))
        assertEquals(RecipeId.APP_NOTIFICATIONS, recipe("వాట్సాప్ మెసేజులు రావట్లేదు"))
        assertEquals(RecipeId.TEXT_TOO_SMALL, recipe("అక్షరాలు చాలా చిన్నగా ఉన్నాయి"))
        assertEquals(RecipeId.DATA_SAVER, recipe("ఇంటర్నెట్ రావట్లేదు"))
    }

    @Test fun tasks() {
        assertEquals(RecipeId.TORCH_ON, recipe("turn on the torch"))
        assertEquals(RecipeId.TORCH_ON, recipe("टॉर्च जला दो"))
        assertEquals(RecipeId.SET_ALARM, recipe("ఉదయం 6 గంటలకు అలారం పెట్టు"))
        assertEquals(RecipeId.VOLUME_UP, recipe("volume penchu"))
    }

    @Test fun appSlot() {
        assertEquals("com.whatsapp", Matcher.match("WhatsApp messages are not coming")?.slots?.get("package"))
        assertEquals("com.whatsapp", Matcher.match("వాట్సాప్ మెసేజులు రావట్లేదు")?.slots?.get("package"))
    }

    @Test fun alarmTime() {
        val m = Matcher.match("set an alarm for 7:30 pm")!!
        assertEquals("19", m.slots["hour"]); assertEquals("30", m.slots["minute"])
        val te = Matcher.match("ఉదయం 6 గంటలకు అలారం పెట్టు")!!
        assertEquals("6", te.slots["hour"]); assertEquals("0", te.slots["minute"])
        val hi = Matcher.match("शाम 7 बजे अलार्म लगा दो")!!
        assertEquals("19", hi.slots["hour"])
    }

    @Test fun noMatchOrTieGivesNull() {
        assertNull(Matcher.match("hello how are you"))
        assertNull(Matcher.match(""))
        // "ring" must not match inside "bring"
        assertNull(Matcher.match("bring me water"))
    }
}

class ConfirmTest {
    @Test fun yesInThreeLanguages() {
        for (s in listOf("yes", "haan", "हाँ", "ठीक है", "అవును", "సరే", "ok do it")) {
            assertEquals(Confirm.Answer.YES, Confirm.read(s), s)
        }
    }

    @Test fun noWinsOverYes() {
        assertEquals(Confirm.Answer.NO, Confirm.read("nahi"))
        assertEquals(Confirm.Answer.NO, Confirm.read("వద్దు"))
        assertEquals(Confirm.Answer.NO, Confirm.read("haan nahi ruko"))
    }

    @Test fun unclearDoesNothing() {
        assertEquals(Confirm.Answer.UNCLEAR, Confirm.read("hmm"))
        assertEquals(Confirm.Answer.UNCLEAR, Confirm.read("यहाँ"))
    }
}
