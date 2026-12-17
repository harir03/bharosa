package app.bharosa.core

import app.bharosa.core.RecipeId.APP_NOTIFICATIONS
import app.bharosa.core.RecipeId.CALLS_SILENT
import app.bharosa.core.RecipeId.DATA_SAVER
import app.bharosa.core.RecipeId.NAVIGATE
import app.bharosa.core.RecipeId.SET_ALARM
import app.bharosa.core.RecipeId.TEXT_TOO_SMALL
import app.bharosa.core.RecipeId.TORCH_ON
import app.bharosa.core.RecipeId.VOLUME_UP
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Review round 3 (REVIEW_candidate-1c.md) B8, B9 and N7, at the matcher.
 * Every recipe now asks a yes first (flow tests in qa/NoActionWithoutYesTest),
 * so these only make the question, or the big-button list, the right one.
 * Hindi and Telugu inputs from the reviewer's probes. // needs native check
 */
class Round4RefusalTest {

    private fun ids(s: String) = Matcher.matchAll(s).map { it.recipe }

    /** B8 item 3: "less", "too loud" and the like are the opposite of volume up: the big-button list. */
    @Test fun b8VolumeTheWrongWayIsNotVolumeUp() {
        for (s in listOf("volume is too loud", "volume too high", "volume bahut zyada hai", "volume jyada hai",
            "volume ekkuva undi", "వాల్యూమ్ ఎక్కువ ఉంది", "volume is high",
            "volume kam", "वॉल्यूम कम", "volume thoda kam", "volume kam please", "volume kum karo", "volume kam karne ko bolo",
            "volume less", "less volume", "make the volume less", "volume minimum", "set volume to low", "volume low karo",
            "volume zero karo", "volume takkuva cheyyi", "వాల్యూమ్ తక్కువ చేయి", "volume taggiyyi", "volume taggistava")) {
            val r = Matcher.read(s)
            assertEquals(emptyList(), r.matches.map { it.recipe }, "\"$s\"")
            assertFalse(r.allRefused, "\"$s\" is an opposite, not a refusal")
        }
    }

    /** A level word that describes the volume still asks for louder; a command for more is louder. */
    @Test fun b8VolumeTooLowStillAsksForLouder() {
        for (s in listOf("volume kam hai", "volume is low", "volume too low", "volume bahut kam hai", "phone has low volume",
            "volume zyada karo", "volume ekkuva cheyyi", "volume high karo", "i can't hear", "volume up"))
            assertEquals(listOf(VOLUME_UP), ids(s), "\"$s\"")
    }

    @Test fun b8TorchAndMapOpposites() {
        for (s in listOf("torch bandh karo", "torch of karo", "shut the torch", "close the torch", "torch hatao", "torch aarpu",
            "close the map", "map band karo")) {
            val r = Matcher.read(s)
            assertEquals(emptyList(), r.matches.map { it.recipe }, "\"$s\"")
            assertFalse(r.allRefused, "\"$s\"")
        }
        assertEquals(listOf(NAVIGATE), ids("take me to a hospital close by"))
    }

    /** Telugu's polite "please don't" (-akandi, -kandi) and "-aku" after a verb stem. */
    @Test fun b8TeluguPoliteDontIsARefusal() {
        val cases = mapOf(
            "torch veyakandi" to TORCH_ON, "టార్చ్ వేయకండి" to TORCH_ON, "torch on cheyyakandi" to TORCH_ON,
            "టార్చ్ ఆన్ చేయకండి" to TORCH_ON, "torch pettakandi" to TORCH_ON, "volume penchakandi" to VOLUME_UP,
            "volume penchaku" to VOLUME_UP, "map teravakandi" to NAVIGATE, "hospital ki teesukellakandi" to NAVIGATE,
        )
        for ((s, id) in cases) {
            val r = Matcher.read(s)
            assertTrue(r.allRefused, "\"$s\": ${r.matches.map { it.recipe }}")
            assertEquals(listOf(id), r.refused, "\"$s\"")
        }
        // The dative "-ku" is not a refusal: "ammaku" (to mother).
        assertEquals(listOf(TORCH_ON), ids("ammaku torch veyyi"))
    }

    /** Recognizers drop the comma: "turn on the torch no wait" takes the torch back. */
    @Test fun b8TrailingTakeBackRefuses() {
        val cases = mapOf(
            "turn on the torch no wait" to TORCH_ON, "turn on the torch wait no" to TORCH_ON, "turn on the torch no no" to TORCH_ON,
            "turn on the torch no dont" to TORCH_ON, "turn on the torch actually no" to TORCH_ON, "torch on oh no" to TORCH_ON,
            "torch on cancel" to TORCH_ON, "torch on kar do ruko" to TORCH_ON, "volume up no wait" to VOLUME_UP,
            "take me to the hospital no wait" to NAVIGATE, "turn on the torch no" to TORCH_ON,
        )
        for ((s, id) in cases) assertEquals(listOf(id), Matcher.read(s).refused.takeIf { Matcher.read(s).allRefused }, "\"$s\"")
        // A polite ending is not a take-back; a Fix keeps a trailing "nahi"; "don't forget" asks for the reminder.
        for (s in listOf("turn on the torch please", "torch on kar do", "torch jalao na", "torch on karo na", "volume badhao na"))
            assertEquals(1, ids(s).size, "\"$s\"")
        assertEquals(listOf(APP_NOTIFICATIONS), ids("whatsapp chalta nahi"))
        assertEquals(listOf(SET_ALARM), ids("8 baje dawai yaad dilana, bhulna mat"))
    }

    @Test fun b8ShortRefusalsOfADo() {
        for (s in listOf("torch no", "not the torch", "nahi torch", "torch na", "don't torch", "skip the torch", "forget the torch",
            "torch chhodo", "torch chhod do", "not the torch and not the volume")) {
            val r = Matcher.read(s)
            assertTrue(r.allRefused, "\"$s\": ${r.matches.map { it.recipe }}")
        }
        assertEquals(listOf(CALLS_SILENT), ids("calls not ringing"))
    }

    /** B9: "no X" reports a fault; it must reach the Fix. */
    @Test fun b9NoPlusAFaultIsTheFix() {
        val cases = mapOf(
            "no internet" to DATA_SAVER, "no data" to DATA_SAVER, "no net" to DATA_SAVER,
            "no messages" to APP_NOTIFICATIONS, "no notifications" to APP_NOTIFICATIONS,
            "no ring" to CALLS_SILENT, "no ringing" to CALLS_SILENT, "no ringtone" to CALLS_SILENT,
            "no letters" to TEXT_TOO_SMALL,
        )
        for ((s, id) in cases) {
            val r = Matcher.read(s)
            assertEquals(listOf(id), r.matches.map { it.recipe }, "\"$s\"")
            assertEquals(emptyList(), r.refused, "\"$s\"")
        }
        // A Do keeps the refusal.
        assertEquals(listOf(TORCH_ON), Matcher.read("no torch").refused)
        assertTrue(Matcher.read("no torch").allRefused)
        assertTrue(Matcher.read("no hospital").allRefused)
    }

    /** N7: a recipe refused in one clause is not also run from another. */
    @Test fun n7RefusedIsNeverAlsoMatched() {
        val r = Matcher.read("turn on the torch and set alarm at 8, no don't set the alarm")
        assertEquals(listOf(TORCH_ON), r.matches.map { it.recipe })
        assertEquals(listOf(SET_ALARM), r.refused)
    }
}
