package app.bharosa.core.qa

import app.bharosa.core.Ladder
import app.bharosa.core.KeywordPicker
import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.RecipeId.CALENDAR_ADD
import app.bharosa.core.RecipeId.CALLS_SILENT
import app.bharosa.core.RecipeId.DATA_SAVER
import app.bharosa.core.RecipeId.NAVIGATE
import app.bharosa.core.RecipeId.SET_ALARM
import app.bharosa.core.RecipeId.TORCH_ON
import app.bharosa.core.RecipeId.VOLUME_UP
import app.bharosa.core.RecipeId.APP_NOTIFICATIONS
import app.bharosa.core.flow.Ending
import app.bharosa.core.flow.Flow
import app.bharosa.core.flow.Reply
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tester round 3: a Fix beside a Do (cfddab4), and requests the matcher turns the wrong way round. */
class Round3CompoundTest {

    private fun ids(s: String) = Matcher.matchAll(s).map { it.recipe }

    @Test fun fixBesideDoGivesBothDoFirst() {
        val cases = mapOf(
            "turn off dnd and set alarm at 8" to listOf(SET_ALARM, CALLS_SILENT),
            "calls are not ringing and set an alarm at 6" to listOf(SET_ALARM, CALLS_SILENT),
            "phone silent hai aur subah 6 baje alarm lagao" to listOf(SET_ALARM, CALLS_SILENT),
            "ఫోన్ మోగట్లేదు, ఉదయం 6 గంటలకు అలారం పెట్టు" to listOf(SET_ALARM, CALLS_SILENT),
            "internet not working and route to hospital" to listOf(NAVIGATE, DATA_SAVER),
            "volume up and calls not ringing" to listOf(VOLUME_UP, CALLS_SILENT),
            "whatsapp messages not coming and torch on" to listOf(TORCH_ON, APP_NOTIFICATIONS),
            "turn off data saver and turn on the torch, it is dark" to listOf(TORCH_ON, DATA_SAVER),
        )
        for ((s, want) in cases) assertEquals(want, ids(s), s)
    }

    @Test fun darknessThatExplainsTheTorchIsDropped() {
        for (s in listOf("it's dark, turn on the torch", "turn on the torch and the screen is dark")) assertEquals(listOf(TORCH_ON), ids(s), s)
    }

    @Test fun twoFixesAloneAreNotCombined() {
        assertEquals(listOf(DATA_SAVER), ids("text is small and data not working"))
    }

    @Test fun repeatsAndChains() {
        assertEquals(listOf(TORCH_ON), ids("torch on and torch on"))
        assertEquals(listOf(SET_ALARM, SET_ALARM), ids("alarm at 7 and alarm at 9"))
        assertEquals(listOf(SET_ALARM, VOLUME_UP, NAVIGATE), ids("set alarm at 7 then volume up then route to temple"))
        val two = Matcher.matchAll("friday doctor at 10 am alarm at 6 pm")
        assertEquals(listOf(CALENDAR_ADD, SET_ALARM), two.map { it.recipe })
        assertEquals(listOf("10", "18"), two.map { it.slots["hour"] })
    }

    /** Through the flow: the Do (alarm, needs a yes) runs first, then the Fix, each with its own yes. */
    @Test fun fixAndDoRunInTheFlowWithTwoYeses() {
        val port = QaPort()
        val flow = Flow(port, Ladder(listOf(KeywordPicker())))
        flow.heard("calls are not ringing and set an alarm at 6")
        port.answer(Reply.Spoken("yes"))
        port.answer(Reply.Spoken("no"))
        assertEquals(listOf("fix SET_ALARM"), port.calls.filter { it.startsWith("fix") })
        val s = port.summaries.single()
        assertEquals(listOf(Ending.DONE, Ending.DECLINED), s.parts.map { it.ending })
        assertEquals(Ending.MIXED, s.ending)
    }

    /**
     * A clause that says "don't" is still run. The torch needs no yes, so
     * "set an alarm at 7 and don't turn on the torch" turns the torch on.
     */
    @Ignore("BUG: a negated clause runs: \"set an alarm at 7 and don't turn on the torch\" and \"alarm 6 baje lagao, torch mat jalana\" give SET_ALARM + TORCH_ON")
    @Test fun aNegatedClauseIsNotARequest() {
        assertEquals(listOf(SET_ALARM), ids("set an alarm at 7 and don't turn on the torch"))
        assertEquals(listOf(SET_ALARM), ids("alarm 6 baje lagao, torch mat jalana"))
        assertEquals(listOf(SET_ALARM), ids("alarm lagao aur torch nahi"))
    }

    /** Recorded through the flow: the torch is switched on with no question after "don't". */
    @Ignore("BUG: same as aNegatedClauseIsNotARequest, seen in the flow: TORCH_ON fix runs")
    @Test fun negatedTorchNeverRunsInTheFlow() {
        val port = QaPort()
        val flow = Flow(port, Ladder(listOf(KeywordPicker())))
        flow.heard("set an alarm at 7 and don't turn on the torch")
        port.pendingAsk?.let { port.answer(Reply.Spoken("yes")) }
        assertFalse("fix TORCH_ON" in port.calls)
    }

    /**
     * "volume" picks VOLUME_UP whatever direction is said, and VOLUME_UP needs
     * no yes: "volume down", "volume kam karo", "వాల్యూమ్ తగ్గించు" make the
     * phone louder. "torch off" / "torch band karo" pick TORCH_ON.
     */
    @Ignore("BUG: opposite direction runs: \"volume down\", \"turn the volume down\", \"volume kam karo\", \"వాల్యూమ్ తగ్గించు\" give VOLUME_UP; \"turn off the torch\", \"torch band karo\" give TORCH_ON")
    @Test fun downAndOffAreNotUpAndOn() {
        for (s in listOf("volume down", "turn the volume down", "volume kam karo", "వాల్యూమ్ తగ్గించు",
            "turn off the torch", "torch off", "torch band karo")) {
            val got = ids(s)
            assertTrue(VOLUME_UP !in got && TORCH_ON !in got, "\"$s\" gave $got")
        }
    }

    /**
     * The plainest English for the text-size Fix gives no match: "text small"
     * and "letters small" are listed as phrases, so a word between them
     * ("text is too small", "letters too small") breaks them. Only a "can't
     * read" or "font" in the sentence saves it. Big-button list, safe side.
     */
    @Ignore("BUG (miss): \"text is too small\", \"the text is too small\", \"letters too small\", \"screen text too small\" give no match")
    @Test fun plainTextTooSmallIsTheTextFix() {
        for (s in listOf("text is too small", "the text is too small", "letters too small", "screen text too small"))
            assertEquals(listOf(RecipeId.TEXT_TOO_SMALL), ids(s), s)
    }
}
