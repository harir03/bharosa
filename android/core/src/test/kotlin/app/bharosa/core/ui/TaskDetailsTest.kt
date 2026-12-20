package app.bharosa.core.ui

import app.bharosa.core.Stage
import app.bharosa.core.Step
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskDetailsTest {
    private val steps = listOf(
        Step(1, Stage.HEARD, "Heard", 200.0), Step(2, Stage.PICKED, "Picked", 0.4),
        Step(3, Stage.DETECT, "Detect", 12.0), Step(4, Stage.DETECT, "Detect again", 3.0),
        Step(5, Stage.ASK, "Ask", null), Step(6, Stage.FIX, "Fix", 1500.0),
    )

    @Test fun stageTimesSumInOrder() {
        assertEquals(listOf(Stage.HEARD to 200.0, Stage.PICKED to 0.4, Stage.DETECT to 15.0, Stage.FIX to 1500.0), TaskDetails.stageTimes(steps))
    }

    @Test fun rowsSayWhatIsUnknown() {
        val rows = TaskDetails.rows(TaskDetails.Inputs(steps, 2400.0, 81, 80, 31.0, 32.5, null, 0, "Keywords", null)).associate { it.label to it.value }
        assertEquals("2.40 s", rows["TOTAL"])
        assertEquals("15 ms", rows["DETECT"])
        assertEquals("81% → 80%", rows["BATTERY"])
        assertEquals("31.0 → 32.5 °C", rows["HEAT"])
        assertEquals("0", rows["NETWORK CALLS"])
        assertEquals("not measured", rows["TOKENS/S"])
        val none = TaskDetails.rows(TaskDetails.Inputs(emptyList(), 5.0, null, null, null, null, null, 1, "Gemini (cloud AI)", 12.34)).associate { it.label to it.value }
        assertEquals("?", none["BATTERY"]); assertEquals("?", none["HEAT"]); assertEquals("12.3", none["TOKENS/S"]); assertEquals("1", none["NETWORK CALLS"])
    }

    @Test fun tokensPerSecondFromTheModelsRateSaysWhenItIsAnEstimate() {
        val rate = app.bharosa.core.model.TokenRate.of("Ringing is off. Shall I turn it on?", 500.0, "test")!!
        val rows = TaskDetails.rows(TaskDetails.Inputs(steps, 900.0, null, null, null, null, null, 0, "Gemma", rate.perSecond, rate.estimated)).associate { it.label to it.value }
        assertEquals(String.format(java.util.Locale.US, "%.1f", rate.perSecond) + " (estimate)", rows["TOKENS/S"])
    }
}
