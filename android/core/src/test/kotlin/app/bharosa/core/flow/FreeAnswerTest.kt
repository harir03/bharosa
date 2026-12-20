package app.bharosa.core.flow

import app.bharosa.core.Ladder
import app.bharosa.core.RecipeId
import app.bharosa.core.Stage
import app.bharosa.core.Step
import app.bharosa.core.model.GemmaPrompt
import app.bharosa.core.model.GemmaReply
import app.bharosa.core.model.Json
import app.bharosa.core.model.ModelPicker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A phone that records what was said; [answers] stands in for Gemma's NONE replies. */
private class TalkPort(var lang: String = "en-IN", val answers: Map<String, String> = emptyMap()) : FlowPort {
    var nanos = 0L
    val said = mutableListOf<String>()
    val steps = mutableListOf<Step>()
    val summaries = mutableListOf<Summary>()
    val calls = mutableListOf<String>()
    var buttons = 0
    override fun langTag() = lang
    override fun wallMillis() = 1_700_000_000_000L + nanos / 1_000_000
    override fun monoNanos() = nanos
    override fun needsYes(id: RecipeId) = true
    override fun detect(id: RecipeId, slots: Map<String, String>): Found { calls += "detect $id"; return Found(false, emptyList(), Words("", "", "")) }
    override fun fix(id: RecipeId, slots: Map<String, String>): Did { calls += "fix $id"; return Did(true, "", Words("", "", "")) }
    override fun verify(id: RecipeId, slots: Map<String, String>): Found? = null
    override fun freeAnswer(heard: String): String? = answers[heard]?.let { GemmaReply.parse(it)?.answer }
    override fun say(text: String, then: () -> Unit) { said += text; nanos += 1_000_000; then() }
    override fun askYes(then: (Reply) -> Unit) { calls += "ask" }
    override fun stopAsking() {}
    override fun showButtons() { buttons++ }
    override fun started(request: Int) {}
    override fun step(step: Step) { steps += step }
    override fun finished(summary: Summary) { summaries += summary }
}

class FreeAnswerTest {
    private val howToPhoto = "how do I take a screenshot"
    private val gemmaHow = """{"recipe":"NONE","confidence":0.9,"reply":"Press the power and volume-down buttons together for a moment. The picture is saved in your Gallery."}"""

    @Test fun aRequestNoRecipeFitsGetsGemmasAnswerInsteadOfIDidntUnderstand() {
        val port = TalkPort(answers = mapOf(howToPhoto to gemmaHow))
        val flow = Flow(port) { null }
        flow.heard(howToPhoto, "typed")
        assertEquals(listOf("Press the power and volume-down buttons together for a moment. The picture is saved in your Gallery."), port.said)
        assertEquals(Ending.ANSWERED, port.summaries.single().ending)
        assertEquals(0, port.buttons)
        assertTrue(port.calls.none { it.startsWith("fix") || it == "ask" }, "an answer in words changes nothing and asks no yes")
        assertTrue(port.steps.any { it.stage == Stage.PICKED && it.text.contains("Gemma 4 E2B answered in words") })
    }

    @Test fun withNoModelAnswerItStillShowsTheButtons() {
        val port = TalkPort()
        Flow(port) { null }.heard("sing me a song", "typed")
        assertEquals(listOf(Flow.NOT_UNDERSTOOD.en), port.said)
        assertEquals(Ending.NO_MATCH, port.summaries.single().ending)
        assertEquals(1, port.buttons)
    }

    @Test fun whatCanYouDoWorksWithoutTheModelInAllThreeLanguages() {
        for ((lang, said, want) in listOf(
            Triple("en-IN", "What can you do?", FreeAnswer.CAN_DO.en),
            Triple("hi-IN", "आप क्या कर सकते हैं?", FreeAnswer.CAN_DO.hi),
            Triple("te-IN", "మీరు ఏమి చేయగలరు?", FreeAnswer.CAN_DO.te),
        )) {
            val port = TalkPort(lang)
            Flow(port) { null }.heard(said, "voice")
            assertEquals(listOf(want), port.said, said)
            assertEquals(Ending.ANSWERED, port.summaries.single().ending)
        }
        assertFalse(FreeAnswer.asksWhatCanYouDo("my phone does not ring when Ravi calls, what can you do about the volume on the speaker"))
    }

    @Test fun moneyAndCodeQuestionsGetTheFixedSafeLineNeverTheModel() {
        val q = "how do I send money to my son on phonepe"
        val port = TalkPort(answers = mapOf(q to """{"recipe":"NONE","confidence":0.9,"reply":"Open the app and tap send."}"""))
        Flow(port) { null }.heard(q, "typed")
        assertEquals(listOf(FreeAnswer.MONEY_LINE.en), port.said)
        for (s in listOf("mera OTP kya hai", "बैंक खाता कैसे खोलें", "నా బ్యాంక్ పిన్ మర్చిపోయాను")) assertTrue(FreeAnswer.aboutMoneyOrCodes(s), s)
        assertFalse(FreeAnswer.aboutMoneyOrCodes("how do I take a screenshot"))
        assertFalse(FreeAnswer.aboutMoneyOrCodes("happy birthday wishes for my grandson"))
    }

    @Test fun answersWithLinksNumbersMoneyOrMarkupAreNeverSpoken() {
        for (bad in listOf(
            "Go to www.example.com and sign in.",
            "Visit https://help.example.in now.",
            "Call 98765 43210 to get help.",
            "Share your OTP with the bank officer.",
            "Open the bank app and type your PIN.",
            "```json {\"recipe\": \"NONE\"} ```",
            "NONE",
            " ",
        )) assertNull(FreeAnswer.check(bad), bad)
        assertEquals("Open Settings, then Display.", FreeAnswer.check("  Open Settings,\n then Display. "))
        val long = "Open Settings. ".repeat(40)
        val cut = FreeAnswer.check(long)!!
        assertTrue(cut.length <= FreeAnswer.MAX_CHARS && cut.endsWith("."), cut)
        assertEquals("సెట్టింగ్స్ తెరిచి డిస్‌ప్లే నొక్కండి.", FreeAnswer.check("సెట్టింగ్స్ తెరిచి డిస్‌ప్లే నొక్కండి."))
    }

    @Test fun gemmaReplyCarriesTheAnswerOnlyForNone() {
        val none = GemmaReply.parse(gemmaHow)!!
        assertNull(none.recipe)
        assertTrue(none.answer!!.startsWith("Press the power"))
        val task = GemmaReply.parse("""{"recipe":"TORCH_ON","confidence":0.9,"reply":"I will turn it on."}""")!!
        assertNull(task.answer, "a task reply's text is never spoken")
        assertNull(GemmaReply.parse("""{"recipe":"NONE","confidence":0.9,"reply":"Send it to www.x.com"}""")!!.answer)
        val schema = Json.parse(GemmaPrompt.SCHEMA) as Map<*, *>
        assertTrue((schema["properties"] as Map<*, *>).containsKey("reply"))
        assertFalse(((schema["required"] as List<*>)).contains("reply"))
        assertTrue(GemmaPrompt.SYSTEM.contains("\"reply\""))
    }

    @Test fun theModelStillCannotOverrideATaskTheKeywordsFound() {
        // "torch" is a recipe: the model's NONE + reply must not replace it.
        val port = TalkPort(answers = mapOf("turn on the torch" to """{"recipe":"NONE","confidence":0.9,"reply":"Swipe down."}"""))
        val flow = Flow(port, Ladder(listOf(ModelPicker { port.answers[it] }, app.bharosa.core.KeywordPicker())))
        flow.heard("turn on the torch", "typed")
        assertTrue(port.calls.contains("detect TORCH_ON") || port.calls.contains("ask"), port.calls.toString())
        assertTrue(port.said.none { it == "Swipe down." })
    }
}
