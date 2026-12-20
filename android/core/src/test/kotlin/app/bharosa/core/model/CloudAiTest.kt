package app.bharosa.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CloudAiTest {
    @Test fun requestIsValidJsonWithTheSamePromptAndSchema() {
        val body = CloudAi.request(GemmaPrompt.SYSTEM, "phone \"silent\"\nplease", GemmaPrompt.SCHEMA, GemmaPrompt.MAX_OUTPUT_TOKENS)
        val o = Json.parse(body) as Map<*, *>
        assertEquals(GemmaPrompt.SYSTEM, o["system"])
        assertEquals("phone \"silent\"\nplease", o["user"])
        assertEquals(GemmaPrompt.SCHEMA, o["schema"])
        assertEquals(GemmaPrompt.MAX_OUTPUT_TOKENS.toDouble(), o["maxTokens"])
        assertNull(o["image"])
        val img = Json.parse(CloudAi.request("s", "u", null, 64, "AAAA")) as Map<*, *>
        assertEquals("AAAA", img["image"]); assertNull(img["schema"])
    }

    @Test fun replyAndErrorsAreRead() {
        assertEquals("{\"recipe\":\"TORCH_ON\",\"confidence\":0.9}", CloudAi.reply("""{"text":"{\"recipe\":\"TORCH_ON\",\"confidence\":0.9}","model":"x","ms":5}"""))
        assertNull(CloudAi.reply("""{"error":"too many requests"}"""))
        assertNull(CloudAi.reply("<html>"))
        assertEquals("HTTP 429: too many requests", CloudAi.error(429, """{"error":"too many requests"}"""))
        assertEquals("HTTP 502", CloudAi.error(502, null))
    }

    @Test fun aCloudReplyStillGoesThroughTheSameChecks() {
        // The cloud cannot add a task: an unknown recipe name is still refused.
        assertNull(GemmaReply.parse(CloudAi.reply("""{"text":"{\"recipe\":\"SEND_MONEY\",\"confidence\":1}"}""")))
        assertTrue(CloudAi.NAME.contains("internet"))
    }
}
