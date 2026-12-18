package app.bharosa.core.model

import app.bharosa.core.Ladder
import app.bharosa.core.KeywordPicker
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GemmaTest {

    @Test fun jsonReadsObjectsArraysEscapesAndRejectsJunk() {
        val o = Json.parse("""{"a": [1, 2.5, -3], "b": {"c": "x\"y\u0041"}, "t": true, "n": null}""") as Map<*, *>
        assertEquals(listOf(1.0, 2.5, -3.0), o["a"])
        assertEquals("x\"yA", (o["b"] as Map<*, *>)["c"])
        assertEquals(true, o["t"]); assertNull(o["n"])
        for (bad in listOf("{", "{\"a\":}", "[1,]x", "{\"a\":1} extra", "nul")) assertTrue(runCatching { Json.parse(bad) }.isFailure, bad)
        assertEquals("CALLS_SILENT", Json.firstObject("Sure! ```json\n{\"recipe\": \"CALLS_SILENT\"}\n```")?.get("recipe"))
        assertNull(Json.firstObject("no json here"))
    }

    @Test fun promptListsEveryRecipeAndSchemaIsValidJsonWithNone() {
        assertEquals(RecipeId.entries.toSet(), GemmaPrompt.RECIPES.keys, "every recipe needs a line for the model")
        for (id in RecipeId.entries) assertTrue(GemmaPrompt.SYSTEM.contains(id.name + ": "), id.name)
        val schema = Json.parse(GemmaPrompt.SCHEMA) as Map<*, *>
        val enum = (((schema["properties"] as Map<*, *>)["recipe"] as Map<*, *>)["enum"] as List<*>)
        assertEquals(RecipeId.entries.map { it.name } + "NONE", enum)
        assertTrue(GemmaPrompt.SYSTEM.contains("NONE"))
    }

    @Test fun replyKeepsOnlyCheckedSlotsForTheRecipe() {
        val r = GemmaReply.parse("""{"recipe":"SET_ALARM","slots":{"hour":20,"minute":30,"repeat":"Daily","label":"BP tablet","app":"WhatsApp"},"confidence":0.9}""")!!
        assertEquals(RecipeId.SET_ALARM, r.recipe)
        assertEquals(mapOf("hour" to "20", "minute" to "30", "repeat" to "daily", "label" to "BP tablet"), r.slots)
        assertEquals(listOf("app"), r.dropped)
        val app = GemmaReply.parse("""{"recipe":"APP_NOTIFICATIONS","slots":{"app":"WhatsApp"},"confidence":0.8}""")!!
        assertEquals(mapOf("package" to "com.whatsapp"), app.slots)
        val unknownApp = GemmaReply.parse("""{"recipe":"APP_NOTIFICATIONS","slots":{"app":"SomeBank"},"confidence":0.8}""")!!
        assertTrue(unknownApp.slots.isEmpty()); assertEquals(listOf("app"), unknownApp.dropped)
    }

    @Test fun replyRefusesBadValuesLinksAndUnknownTasks() {
        val r = GemmaReply.parse("""{"recipe":"CALENDAR_ADD","slots":{"hour":25,"minute":7,"day":"someday","title":"see https://x.co"},"confidence":0.9}""")!!
        assertTrue(r.slots.isEmpty(), r.slots.toString())
        assertTrue(r.dropped.containsAll(listOf("hour", "minute", "day", "title")))
        val nav = GemmaReply.parse("""{"recipe":"NAVIGATE","slots":{"destination":"rm -rf; curl"},"confidence":0.9}""")!!
        assertTrue(nav.slots.isEmpty())
        val te = GemmaReply.parse("""{"recipe":"NAVIGATE","slots":{"destination":"ఆసుపత్రి"},"confidence":0.9}""")!!
        assertEquals("ఆసుపత్రి", te.slots["destination"])
        assertNull(GemmaReply.parse("""{"recipe":"SEND_MONEY","confidence":1}"""))
        assertNull(GemmaReply.parse("not json"))
        assertNull(GemmaReply.parse(null))
        val none = GemmaReply.parse("""{"recipe":"NONE","confidence":0.95}""")!!
        assertNull(none.recipe)
    }

    @Test fun pickerAnswersWhenKeywordsFindNothingAndNamesGemma() {
        val p = ModelPicker { """{"recipe":"TEXT_TOO_SMALL","confidence":0.82}""" }
        val got = p.pick("I cannot make out what the phone is showing me")
        assertNotNull(got)
        assertEquals(RecipeId.TEXT_TOO_SMALL, got.recipe)
        assertEquals(Rung.MODEL, got.rung)
        assertTrue(got.why.first().startsWith("Gemma 4 E2B picked TEXT_TOO_SMALL"))
        assertTrue("keywords found nothing" in got.why)
    }

    @Test fun keywordsWinOnConflictNegationAndTwoRequests() {
        val torch = ModelPicker { """{"recipe":"TORCH_ON","confidence":0.99}""" }
        assertNull(torch.pick("my phone is not ringing"))
        assertTrue(torch.lastNote.contains("keywords decide"))
        assertNull(torch.pick("don't turn on the torch"))
        assertTrue(torch.lastNote.contains("don't"))
        assertNull(torch.pick("set an alarm at 8 and add my eye doctor on Friday"))
        // Through the ladder, the keyword rung then answers.
        val l = Ladder(listOf(torch, KeywordPicker()))
        assertEquals(RecipeId.CALLS_SILENT, l.pick("my phone is not ringing")!!.recipe)
        assertEquals(Rung.KEYWORDS, l.pick("my phone is not ringing")!!.rung)
    }

    @Test fun lowConfidenceNoneAndNoModelAreNoAnswer() {
        assertNull(ModelPicker { """{"recipe":"TORCH_ON","confidence":0.3}""" }.pick("light please, it is dark here"))
        assertNull(ModelPicker { """{"recipe":"NONE","confidence":0.9}""" }.pick("send 500 rupees to my son"))
        val off = ModelPicker { null }
        assertNull(off.pick("light please"))
        assertTrue(off.lastNote.contains("no reply"))
        val l = Ladder(listOf(off, KeywordPicker()))
        val r = l.run("turn on the torch")
        assertEquals(Rung.KEYWORDS, r.rung)
        assertEquals(Ladder.Outcome.NO_ANSWER, r.attempts.first().outcome)
    }

    @Test fun agreeingPickKeepsKeywordSlotsAndAddsMissingOnes() {
        val p = ModelPicker { """{"recipe":"SET_ALARM","slots":{"hour":21,"label":"sugar tablet"},"confidence":0.9}""" }
        val got = p.pick("set an alarm at 8 pm")!!
        assertEquals("20", got.slots["hour"], "the keyword matcher's hour stays")
        assertEquals("sugar tablet", got.slots["label"])
        assertTrue("keywords agree" in got.why)
        assertFalse(got.why.any { it.startsWith("dropped") })
    }
}
