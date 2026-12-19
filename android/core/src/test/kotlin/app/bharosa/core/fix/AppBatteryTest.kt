package app.bharosa.core.fix

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AppBatteryTest {
    private val held = AppBatteryState("com.whatsapp", "WhatsApp", installed = true, ignoringBatteryOptimizations = false)

    @Test fun heldAppIsAFaultWithAPageAndAGuide() {
        val p = AppBattery.decide(held)
        assertTrue(p.fault)
        assertNotNull(p.guide)
        assertTrue(p.say.en.startsWith("Battery saving is holding WhatsApp back"))
        assertTrue(p.say.en.endsWith("?"), "asks before opening")
        assertTrue(p.readout.any { it.contains("Unrestricted") })
    }

    @Test fun unrestrictedOrMissingIsNoFault() {
        assertFalse(AppBattery.decide(held.copy(ignoringBatteryOptimizations = true)).fault)
        val gone = AppBattery.decide(held.copy(installed = false))
        assertFalse(gone.fault)
        assertEquals("WhatsApp is not on this phone.", gone.say.en)
    }

    @Test fun verifyReadsItBack() {
        assertEquals(Result.PASS, AppBattery.verify(held.copy(ignoringBatteryOptimizations = true)).result)
        val still = AppBattery.verify(held)
        assertEquals(Result.FAIL, still.result)
        assertTrue(still.say.en.contains("Unrestricted"))
    }

    @Test fun lateWordsPickThisRecipeAndKeepTheApp() {
        for (t in listOf("WhatsApp messages come late", "My messages only come when I open WhatsApp",
            "व्हाट्सएप के मैसेज देर से आते हैं", "whatsapp message late aate hain",
            "వాట్సాప్ మెసేజులు ఆలస్యంగా వస్తున్నాయి", "whatsapp messages late ga vastunnayi")) {
            val m = Matcher.read(t).matches.singleOrNull()
            assertEquals(RecipeId.MESSAGES_LATE, m?.recipe, t)
            assertEquals("com.whatsapp", m?.slots?.get("package"), t)
        }
    }

    @Test fun messagesNotComingStaysTheNotificationRecipe() {
        for (t in listOf("WhatsApp messages have stopped coming", "व्हाट्सएप पर मैसेज नहीं आ रहे", "వాట్సాప్ మెసేజులు రావట్లేదు"))
            assertEquals(RecipeId.APP_NOTIFICATIONS, Matcher.read(t).matches.singleOrNull()?.recipe, t)
    }

    @Test fun laterIsNotLate() {
        assertFalse(Matcher.read("remind me later").matches.any { it.recipe == RecipeId.MESSAGES_LATE })
    }
}
