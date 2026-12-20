package app.bharosa.core.model

import app.bharosa.core.check.ScamPrompt
import app.bharosa.core.drive.StepPrompt
import app.bharosa.core.explain.ExplainTour
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The app's requests against the endpoint's own rules (api/ai.mjs at the repo
 * root): the header it demands, the field names it reads, the size caps it
 * answers 413 to, and the "text" field it answers with. Read from the file, so
 * a change on either side fails here instead of on the phone.
 */
class CloudAiContractTest {
    private val js: String by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "api/ai.mjs") }.firstOrNull { it.isFile }?.readText()
            ?: fail("api/ai.mjs not found above ${File("").absolutePath}")
    }
    private fun const(name: String): Int =
        Regex("const $name = ([0-9_]+)").find(js)?.groupValues?.get(1)?.replace("_", "")?.toInt() ?: fail("$name not in api/ai.mjs")
    private fun str(name: String): String = Regex("const $name = \"([^\"]+)\"").find(js)?.groupValues?.get(1) ?: fail("$name not in api/ai.mjs")

    @Test fun headerAndFieldsMatchTheEndpoint() {
        assertEquals(str("APP_HEADER"), CloudAi.APP_HEADER)
        assertEquals(str("APP_VALUE"), CloudAi.APP_VALUE)
        for (f in listOf("system", "user", "schema", "maxTokens", "image")) assertTrue("b.$f" in js, "endpoint reads $f")
        assertTrue("json({ text," in js, "endpoint answers with text")
        assertTrue(CloudAi.ENDPOINT.startsWith("https://") && CloudAi.ENDPOINT.endsWith("/api/ai"))
    }

    @Test fun everyPromptTheAppSendsFitsTheEndpointsCaps() {
        val maxSystem = const("MAX_SYSTEM"); val maxUser = const("MAX_USER"); val maxSchema = const("MAX_SCHEMA"); val maxTokens = const("MAX_TOKENS")
        val bigPage = (1..400).joinToString("\n") { "$it • a fairly long button label number $it on a busy page" }
        val prompts = listOf(
            Triple("gemma", GemmaPrompt.SYSTEM, GemmaPrompt.SCHEMA) to GemmaPrompt.MAX_OUTPUT_TOKENS,
            Triple("step", StepPrompt.SYSTEM, StepPrompt.SCHEMA) to StepPrompt.MAX_OUTPUT_TOKENS,
            Triple("explain", ExplainTour.SYSTEM, ExplainTour.SCHEMA) to ExplainTour.MAX_OUTPUT_TOKENS,
            Triple("scam", ScamPrompt.SYSTEM, ScamPrompt.SCHEMA) to ScamPrompt.MAX_OUTPUT_TOKENS,
        )
        for ((p, tokens) in prompts) {
            val (name, system, schema) = p
            assertTrue(system.length <= maxSystem, "$name system ${system.length} > $maxSystem")
            assertTrue(schema.length <= maxSchema, "$name schema ${schema.length} > $maxSchema")
            assertTrue(tokens <= maxTokens, "$name tokens $tokens > $maxTokens")
        }
        // The user part is cut to the endpoint's cap however long the page is.
        val body = CloudAi.request(StepPrompt.SYSTEM, StepPrompt.user("x".repeat(500), "WhatsApp", List(20) { "tapped ${"y".repeat(200)}" }, bigPage + bigPage), StepPrompt.SCHEMA, 64)
        val o = Json.parse(body) as Map<*, *>
        assertTrue((o["user"] as String).length <= maxUser, "user ${(o["user"] as String).length} > $maxUser")
        assertTrue((o["system"] as String).isNotEmpty())
        assertTrue((o["user"] as String).startsWith("Task: "), "the task stays whole; the page's tail is cut")
        assertEquals(maxUser, CloudAi.MAX_USER); assertEquals(maxSystem, CloudAi.MAX_SYSTEM); assertEquals(maxTokens, CloudAi.MAX_TOKENS)
        // maxTokens is kept inside the endpoint's range.
        assertEquals(maxTokens.toDouble(), (Json.parse(CloudAi.request("s", "u", null, 5000)) as Map<*, *>)["maxTokens"])
    }

    @Test fun anEmojiIsNeverCutInHalf() {
        val s = "a".repeat(CloudAi.MAX_USER - 1) + "😀" + "b"
        val cut = CloudAi.cut(s, CloudAi.MAX_USER)
        assertEquals(CloudAi.MAX_USER - 1, cut.length)
        assertTrue(cut.none { Character.isSurrogate(it) })
    }

    @Test fun healthLineSaysWhatHappened() {
        CloudHealth.reset()
        assertEquals("Cloud AI: no call yet", CloudHealth.line())
        CloudHealth.succeeded(850.4, 1L)
        assertEquals("Cloud AI: last call OK (850 ms)", CloudHealth.line())
        CloudHealth.failed(CloudHealth.why("UnknownHostException", "Unable to resolve host"), 2L)
        assertEquals("Cloud AI: last call failed: no internet (the server's name could not be looked up)", CloudHealth.line())
        assertEquals("no answer in time (slow or no internet)", CloudHealth.why("SocketTimeoutException"))
        assertEquals("secure connection failed (SSLHandshakeException)", CloudHealth.why("SSLHandshakeException"))
        assertEquals("IOException: boom", CloudHealth.why("IOException", "boom"))
        CloudHealth.failed(CloudAi.error(403, """{"error":"not the Bharosa app"}"""), 3L)
        assertEquals("Cloud AI: last call failed: HTTP 403: not the Bharosa app", CloudHealth.line())
        assertEquals(3, CloudHealth.calls)
        for (l in listOf("en", "hi", "te")) assertTrue(CloudHealth.DOWN.get(l).isNotBlank())
        CloudHealth.reset()
    }
}
