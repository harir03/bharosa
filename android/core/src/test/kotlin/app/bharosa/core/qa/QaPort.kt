package app.bharosa.core.qa

import app.bharosa.core.RecipeId
import app.bharosa.core.Step
import app.bharosa.core.fix.Risk
import app.bharosa.core.flow.Did
import app.bharosa.core.flow.FlowPort
import app.bharosa.core.flow.Found
import app.bharosa.core.flow.Reply
import app.bharosa.core.flow.Summary
import app.bharosa.core.flow.Words

/**
 * Tester's fake phone for the QA tests. Uses the real Risk.needsYes (the
 * same rule the app's Recipe.needsYes defaults to), always finds a fault,
 * and records every call so a test can prove a fix never ran.
 */
internal class QaPort(var lang: String = "en-IN") : FlowPort {
    var nanos = 0L
    val calls = mutableListOf<String>()
    val steps = mutableListOf<Step>()
    val summaries = mutableListOf<Summary>()
    var pendingAsk: ((Reply) -> Unit)? = null
    var buttonsShown = 0

    override fun langTag() = lang
    override fun wallMillis() = 1_766_000_000_000L + nanos / 1_000_000
    override fun monoNanos() = nanos
    override fun needsYes(id: RecipeId) = Risk.needsYes(id)
    override fun detect(id: RecipeId, slots: Map<String, String>): Found {
        calls += "detect $id"; nanos += 1_000_000
        return Found(true, listOf("fault for $id"), Words("Found it. Shall I fix it?", "ठीक करूँ?", "సరిచేయనా?"))
    }
    override fun fix(id: RecipeId, slots: Map<String, String>): Did {
        calls += "fix $id"; nanos += 1_000_000
        return Did(true, "fixed $id", Words("Done.", "हो गया।", "అయిపోయింది."))
    }
    override fun verify(id: RecipeId, slots: Map<String, String>): Found? {
        calls += "verify $id"; return Found(false, listOf("ok"), Words("", "", ""))
    }
    /** Undo is recorded like a fix, so a test can prove it never ran. */
    override fun undo(id: RecipeId): Did {
        calls += "undo $id"; nanos += 1_000_000
        return Did(true, "put back $id", Words("Put back.", "वापस कर दिया।", "వెనక్కి పెట్టాను."))
    }
    val said = mutableListOf<String>()
    override fun say(text: String, then: () -> Unit) { said += text; nanos += 1_000_000; then() }
    override fun askYes(then: (Reply) -> Unit) { calls += "ask"; pendingAsk = then }
    override fun stopAsking() { calls += "stopAsking"; pendingAsk = null }
    override fun showButtons() { buttonsShown++ }
    override fun started(request: Int) { calls += "started $request" }
    override fun step(step: Step) { steps += step }
    override fun finished(summary: Summary) { summaries += summary }

    fun answer(r: Reply) { val cb = pendingAsk ?: error("no ask pending"); pendingAsk = null; cb(r) }
    val fixed: Boolean get() = calls.any { it.startsWith("fix ") }
    val undone: Boolean get() = calls.any { it.startsWith("undo ") }
}
