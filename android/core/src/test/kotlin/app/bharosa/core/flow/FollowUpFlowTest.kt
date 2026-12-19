package app.bharosa.core.flow

import app.bharosa.core.Confirm
import app.bharosa.core.Pick
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung
import app.bharosa.core.Stage
import app.bharosa.core.Step
import app.bharosa.core.fix.FollowUp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A phone whose port asks for missing details, as MainActivity's does. */
private class AskingPhone : FlowPort {
    var nanos = 0L
    val calls = mutableListOf<String>()
    val said = mutableListOf<String>()
    val steps = mutableListOf<Step>()
    val summaries = mutableListOf<Summary>()
    val slotsSeen = mutableListOf<Map<String, String>>()
    var pendingAsk: ((Reply) -> Unit)? = null
    val timers = mutableListOf<Pair<Long, () -> Unit>>()
    override fun langTag() = "en-IN"
    override fun wallMillis() = 1_700_000_000_000L + nanos / 1_000_000
    override fun monoNanos() = nanos
    override fun needsYes(id: RecipeId) = true
    override fun detect(id: RecipeId, slots: Map<String, String>): Found {
        calls += "detect $id"; slotsSeen += slots; nanos += 5_000_000
        return Found(true, listOf("Task: $id"), Words("Shall I add it at ${slots["hour"]}?", "", ""))
    }
    override fun fix(id: RecipeId, slots: Map<String, String>): Did { calls += "fix $id"; return Did(true, "done", Words("Added.", "", "")) }
    override fun verify(id: RecipeId, slots: Map<String, String>): Found? = null
    override fun missing(id: RecipeId, slots: Map<String, String>) = FollowUp.of(id, slots)
    override fun later(ms: Long, then: () -> Unit) { timers += ms to then }
    override fun say(text: String, then: () -> Unit) { said += text; nanos += 5_000_000; then() }
    override fun askYes(then: (Reply) -> Unit) { calls += "ask"; pendingAsk = then }
    override fun stopAsking() { pendingAsk = null }
    override fun showButtons() { calls += "buttons" }
    override fun started(request: Int) {}
    override fun step(step: Step) { steps += step }
    override fun finished(summary: Summary) { summaries += summary }
    fun answer(r: Reply) { val cb = pendingAsk ?: error("no ask pending"); pendingAsk = null; nanos += 1_000_000_000; cb(r) }
    fun answer(text: String) = answer(Reply.Spoken(text))
    fun fireTimers() { val t = timers.toList(); timers.clear(); t.forEach { (ms, f) -> nanos += ms * 1_000_000; f() } }
    fun texts(stage: Stage) = steps.filter { it.stage == stage }.map { it.text }
}

private val EYE = Pick(RecipeId.CALENDAR_ADD, mapOf("day" to "FRIDAY", "title" to "eye doctor"), Rung.KEYWORDS, 3.0)

class FollowUpFlowTest {
    private fun start(p: Pick = EYE): Pair<AskingPhone, Flow> {
        val port = AskingPhone()
        val flow = Flow(port) { _: String -> p }
        flow.heard("add my eye doctor on Friday", "typed")
        return port to flow
    }

    @Test fun asksOnlyTheTimeThenTheYesWithEverythingKept() {
        val (port, flow) = start()
        assertEquals("What time on Friday?", port.said.last())
        assertEquals(listOf("ask"), port.calls, "nothing is read or changed before the answer")
        port.answer("4 in the evening")
        assertEquals(listOf("ask", "detect CALENDAR_ADD", "ask"), port.calls)
        assertEquals(mapOf("day" to "FRIDAY", "title" to "eye doctor", "hour" to "16", "minute" to "0"), port.slotsSeen.single())
        assertEquals("Shall I add it at 16?", port.said.last())
        port.answer("yes")
        assertEquals(listOf("ask", "detect CALENDAR_ADD", "ask", "fix CALENDAR_ADD"), port.calls)
        assertFalse(flow.busy)
        assertTrue(port.texts(Stage.ANSWER).first().startsWith("Missing time given"))
    }

    @Test fun theTimeAnswerIsNeverTakenAsTheYes() {
        val (port, _) = start()
        port.answer("yes, at 4 pm")
        assertFalse("fix CALENDAR_ADD" in port.calls, "the yes question still comes after the time")
    }

    @Test fun noEndsWithNothingChanged() {
        val (port, flow) = start()
        port.answer("no, leave it")
        assertEquals(listOf("ask"), port.calls)
        assertFalse(flow.busy)
        assertEquals(Ending.DECLINED, port.summaries.single().ending)
    }

    @Test fun tappedNoEndsToo() {
        val (port, _) = start()
        port.answer(Reply.Tapped(Confirm.Answer.NO))
        assertEquals(Ending.DECLINED, port.summaries.single().ending)
    }

    @Test fun noTimeInTheAnswerGoesOnAsBeforeAndAsksOnce() {
        val (port, _) = start()
        port.answer("the clinic one")
        assertTrue(port.said.any { it == "I didn't catch a time." }, port.said.toString())
        assertEquals(listOf("ask", "detect CALENDAR_ADD", "ask"), port.calls, "asked once, then the old path")
        assertEquals(mapOf("day" to "FRIDAY", "title" to "eye doctor"), port.slotsSeen.single())
    }

    @Test fun silenceRunsOutWithNothingChanged() {
        val (port, flow) = start()
        port.fireTimers()
        assertFalse(flow.busy)
        assertEquals(Ending.UNCLEAR, port.summaries.single().ending)
        assertEquals(listOf("ask"), port.calls)
    }

    @Test fun lateAnswerIsIgnored() {
        val (port, _) = start()
        port.nanos += 120_000_000_000
        port.answer("4 pm")
        assertFalse("detect CALENDAR_ADD" in port.calls)
        assertEquals(Ending.UNCLEAR, port.summaries.single().ending)
    }

    @Test fun timeAlreadyHeardAsksNothingExtra() {
        val (port, _) = start(EYE.copy(slots = EYE.slots + mapOf("hour" to "11", "minute" to "0")))
        assertEquals(listOf("detect CALENDAR_ADD", "ask"), port.calls)
    }

    @Test fun portsWithoutTheHookBehaveAsBefore() {
        val port = AskingPhone()
        val plain = object : FlowPort by port { override fun missing(id: RecipeId, slots: Map<String, String>) = null }
        Flow(plain) { _: String -> EYE }.heard("add my eye doctor on Friday")
        assertEquals(listOf("detect CALENDAR_ADD", "ask"), port.calls)
    }

    /** 19 Dec: words typed in the request box while Bharosa asks are the answer (MainActivity.go), and the readout says so. */
    @Test fun typedAnswersFillTheTimeAndTheYes() {
        val (port, flow) = start()
        port.answer(Reply.Spoken("4 in the evening", "typed"))
        assertEquals(mapOf("day" to "FRIDAY", "title" to "eye doctor", "hour" to "16", "minute" to "0"), port.slotsSeen.single())
        assertTrue(port.texts(Stage.ANSWER).any { it.contains("typed \"4 in the evening\"") })
        port.answer(Reply.Spoken("yes", "typed"))
        assertEquals(listOf("ask", "detect CALENDAR_ADD", "ask", "fix CALENDAR_ADD"), port.calls)
        assertTrue(port.texts(Stage.ANSWER).any { it.startsWith("YES (typed") })
        assertFalse(flow.busy)
    }

    /** The slide 9 sentence through the real keyword picker: the alarm has its time, so only Friday's visit asks for one. */
    @Test fun slideNineSentenceAsksTheTimeOnlyForTheCalendarPart() {
        val port = AskingPhone()
        val flow = Flow(port, app.bharosa.core.Ladder.keywordsOnly())
        flow.heard("Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday", "typed")
        assertEquals(RecipeId.SET_ALARM.name, port.calls.firstOrNull { it.startsWith("detect") }?.removePrefix("detect "))
        port.answer("yes")                                  // the alarm's yes
        assertEquals("What time on Friday?", port.said.last())
        port.answer(Reply.Spoken("10 in the morning", "typed"))
        assertEquals("10", port.slotsSeen.last()["hour"])
        assertEquals("FRIDAY", port.slotsSeen.last()["day"])
    }
}
