package app.bharosa.core

import app.bharosa.core.RecipeId.APP_NOTIFICATIONS
import app.bharosa.core.RecipeId.CALENDAR_ADD
import app.bharosa.core.RecipeId.CALLS_SILENT
import app.bharosa.core.RecipeId.NAVIGATE
import app.bharosa.core.RecipeId.SET_ALARM
import app.bharosa.core.RecipeId.TORCH_ON
import app.bharosa.core.RecipeId.VOLUME_UP
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Review B6: a request that says "don't" never runs, the opposite direction
 * is not the recipe, and an undo that names a change is not that change.
 * Hindi and Telugu inputs written by the matcher builder. // needs native check
 */
class RefusalTest {

    private fun ids(s: String) = Matcher.matchAll(s).map { it.recipe }

    @Test fun aRefusedDoIsRefusedNotRun() {
        val cases = mapOf(
            "don't turn on the torch" to TORCH_ON,
            "please do not turn on the torch" to TORCH_ON,
            "torch mat jalao" to TORCH_ON,
            "टॉर्च मत जलाओ" to TORCH_ON,
            "torch na jalao" to TORCH_ON,
            "torch nahi chahiye" to TORCH_ON,
            "torch vaddu" to TORCH_ON,
            "టార్చ్ వద్దు" to TORCH_ON,
            "టార్చ్ వేయొద్దు" to TORCH_ON,
            "volume mat badhao" to VOLUME_UP,
            "do not increase the volume" to VOLUME_UP,
            "వాల్యూమ్ పెంచొద్దు" to VOLUME_UP,
            "don't take me to the hospital" to NAVIGATE,
            "hospital mat le chalo" to NAVIGATE,
            "don't set an alarm" to SET_ALARM,
            "alarm mat lagao" to SET_ALARM,
        )
        for ((s, id) in cases) {
            val r = Matcher.read(s)
            assertEquals(emptyList(), r.matches.map { it.recipe }, "\"$s\"")
            assertEquals(listOf(id), r.refused, "\"$s\"")
            assertTrue(Matcher.refused(s), "\"$s\"")
            assertEquals(null, Matcher.match(s), "\"$s\"")
        }
    }

    @Test fun aRefusedClauseLeavesTheRest() {
        val cases = mapOf(
            "set alarm at 8 and don't turn on the torch" to listOf(SET_ALARM),
            "set an alarm at 7 and don't turn on the torch" to listOf(SET_ALARM),
            "set alarm at 8 and do not change the volume" to listOf(SET_ALARM),
            "alarm 6 baje lagao, torch mat jalana" to listOf(SET_ALARM),
            "alarm lagao aur torch nahi" to listOf(SET_ALARM),
            "set alarm at 8 don't turn on the torch" to listOf(SET_ALARM),
            "set alarm at 6, no need to turn off dnd" to listOf(SET_ALARM),
            "don't turn on the torch, set an alarm at 6" to listOf(SET_ALARM),
            "torch on and no alarm" to listOf(TORCH_ON),
            "8 baje dawai yaad dilana, bhulna mat" to listOf(SET_ALARM),
            "रात 8 बजे दवाई याद दिलाना मत भूलना" to listOf(SET_ALARM),
            "8 గంటలకు మందు గుర్తు చేయి మర్చిపోవద్దు" to listOf(SET_ALARM),
            "don't forget to remind me at 8" to listOf(SET_ALARM),
        )
        for ((s, want) in cases) {
            assertEquals(want, ids(s), "\"$s\"")
            assertFalse(Matcher.refused(s), "\"$s\"")
        }
        assertEquals(listOf(TORCH_ON), Matcher.read("set alarm at 8 and don't turn on the torch").refused)
    }

    @Test fun aBareNoTakesBackTheRequestBeforeIt() {
        for (s in listOf("torch on karo, nahi nahi, rehne do", "turn on the torch. no, don't")) {
            assertEquals(emptyList(), ids(s), s)
            assertTrue(Matcher.refused(s), s)
        }
    }

    /** The "not" that describes a fault stays a Fix request. */
    @Test fun aFaultNotIsNotARefusal() {
        val cases = mapOf(
            "calls not ringing" to CALLS_SILENT,
            "my calls don't ring" to CALLS_SILENT,
            "phone does not ring when someone calls" to CALLS_SILENT,
            "whatsapp messages don't come" to APP_NOTIFICATIONS,
            "व्हाट्सएप पर मैसेज नहीं आ रहे" to APP_NOTIFICATIONS,
            "whatsapp chalta nahi" to APP_NOTIFICATIONS,
            "awaaz badha do, kuch sunai nahi deta" to VOLUME_UP,
            "volume kam hai" to VOLUME_UP,
            "whatsapp वापस चालू करो" to APP_NOTIFICATIONS,
        )
        for ((s, id) in cases) assertEquals(listOf(id), ids(s), "\"$s\"")
    }

    @Test fun oppositesGiveNoMatchAndNoRefusal() {
        for (s in listOf("volume down", "turn the volume down", "volume kam karo", "वॉल्यूम कम करो", "వాల్యూమ్ తగ్గించు",
            "lower the volume", "turn off the torch", "torch off", "torch band karo", "टॉर्च बंद करो",
            "cancel the alarm", "alarm band karo", "cancel my doctor appointment on friday")) {
            val r = Matcher.read(s)
            assertEquals(emptyList(), r.matches.map { it.recipe }, "\"$s\"")
            assertFalse(r.allRefused, "\"$s\"")
        }
        // An opposite word near another request's words is that request's.
        assertEquals(listOf(SET_ALARM, CALLS_SILENT), ids("turn off dnd and set alarm at 8"))
        assertEquals(listOf(TORCH_ON), ids("turn on the torch"))
        assertEquals(listOf(TORCH_ON), ids("no, turn on the torch"))
    }

    @Test fun undoNamingAChangeIsNotThatChange() {
        for (s in listOf("undo the alarm", "undo the volume", "put the volume back", "volume pehle jaisa karo"))
            assertEquals(emptyList(), ids(s), s)
        assertEquals(listOf(NAVIGATE), ids("take me back to the hospital"))
    }

    @Test fun twoDosInOneClauseEachTakeTheirOwnRefusal() {
        assertEquals(listOf(SET_ALARM), ids("alarm at 8 and don't add the doctor on friday"))
        assertEquals(listOf(SET_ALARM, CALENDAR_ADD), ids("Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday"))
    }
}
