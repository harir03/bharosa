package app.bharosa.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LiteRtTest {

    @Test fun userMessageIsOneTextPartAndEscapes() {
        val m = LiteRtMessages.user("बैटरी \"जल्दी\"\nखत्म")
        val o = Json.parse(m) as Map<*, *>
        assertEquals("user", o["role"])
        val parts = o["content"] as List<*>
        assertEquals(1, parts.size)
        assertEquals(mapOf("type" to "text", "text" to "बैटरी \"जल्दी\"\nखत्म"), parts[0])
    }

    @Test fun imageComesBeforeTheQuestion() {
        val o = Json.parse(LiteRtMessages.userWithImage("what is this?", "AAEC/+==")) as Map<*, *>
        val parts = o["content"] as List<*>
        assertEquals(mapOf("type" to "image", "blob" to "AAEC/+=="), parts[0])
        assertEquals("what is this?", (parts[1] as Map<*, *>)["text"])
    }

    @Test fun systemPrefaceIsAnArrayWithOneSystemMessage() {
        val a = Json.parse(LiteRtMessages.systemPreface(GemmaPrompt.SYSTEM), maxDepth = 32) as List<*>
        assertEquals(1, a.size)
        val m = a[0] as Map<*, *>
        assertEquals("system", m["role"])
        assertEquals(GemmaPrompt.SYSTEM, ((m["content"] as List<*>)[0] as Map<*, *>)["text"])
        assertEquals("Be short.\n\nhello", LiteRtMessages.inline(" Be short. ", "hello"))
    }

    @Test fun replyTextReadsPartsStringsAndStats() {
        val reply = """{"role":"assistant","content":[{"type":"text","text":"{\"recipe\": \"TORCH_ON\""},{"type":"text","text":", \"confidence\": 0.9}"}],
            "finish_reason":"stop","executor_stats":{"a":{"b":{"c":{"d":{"e":{"f":{"g":{"h":{"i":1}}}}}}}}}}"""
        assertEquals("{\"recipe\": \"TORCH_ON\", \"confidence\": 0.9}", LiteRtMessages.replyText(reply))
        assertEquals("TORCH_ON", Json.firstObject(LiteRtMessages.replyText(reply)!!)?.get("recipe"))
        assertEquals("hi", LiteRtMessages.replyText("""{"role":"assistant","content":"hi"}"""))
        assertEquals("hi", LiteRtMessages.replyText("""{"message":{"content":[{"type":"text","text":"hi"}]}}"""))
        assertEquals("ok", LiteRtMessages.replyText("""{"content":[{"type":"image","blob":"x"},{"text":"ok"}]}"""))
        for (bad in listOf(null, "", "not json", """{"content":[]}""", """{"content":"  "}""", "[1,2]")) assertNull(LiteRtMessages.replyText(bad), bad.toString())
    }

    @Test fun statusWordsAndVersion() {
        assertEquals("Ok", LiteRtStatus.name(0))
        assertEquals("NotFound", LiteRtStatus.name(5))
        assertEquals("Unauthenticated", LiteRtStatus.name(16))
        assertEquals("status 99", LiteRtStatus.name(99))
        assertEquals("Internal: cannot open model", LiteRtStatus.describe(13, " cannot open model\nmore detail"))
        assertEquals("Internal", LiteRtStatus.describe(13, null))
        assertTrue(LiteRtStatus.compatible(1, 2)); assertTrue(LiteRtStatus.compatible(1, 5))
        assertFalse(LiteRtStatus.compatible(1, 1)); assertFalse(LiteRtStatus.compatible(2, 0)); assertFalse(LiteRtStatus.compatible(0, 9))
    }

    @Test fun backendsGoVisionFirstThenTextGpuBeforeCpu() {
        assertEquals(listOf("gpu" to "gpu", "cpu" to "cpu", "gpu" to null, "cpu" to null), NativeGemmaPlan.TRIES.map { it.backend to it.vision })
    }

    @Test fun pickedFileCheck() {
        assertEquals(ModelFile.Verdict.OK, ModelFile.check("gemma-4-E2B-it.litertlm", 3_000_000_000L))
        assertEquals(ModelFile.Verdict.OK, ModelFile.check("Gemma-4-E2B-it (1).LITERTLM ", null))
        assertEquals(ModelFile.Verdict.WRONG_KIND, ModelFile.check("gemma.task", 3_000_000_000L))
        assertEquals(ModelFile.Verdict.WRONG_KIND, ModelFile.check("gemma-4-E2B-it.litertlm.crdownload", 3_000_000_000L))
        assertEquals(ModelFile.Verdict.WRONG_KIND, ModelFile.check(null, 3_000_000_000L))
        assertEquals(ModelFile.Verdict.TOO_SMALL, ModelFile.check("gemma-4-E2B-it.litertlm", 12_345L))
        assertTrue(ModelFile.PAGE.startsWith("https://huggingface.co/litert-community/"))
    }

    @Test fun screenState() {
        val s = ModelFile::state
        assertEquals(ModelFile.State.NO_ENGINE, s(false, true, false, false, false))
        assertEquals(ModelFile.State.NO_FILE, s(true, false, false, false, false))
        assertEquals(ModelFile.State.PICKED, s(true, true, false, false, false))
        assertEquals(ModelFile.State.LOADING, s(true, true, true, false, false))
        assertEquals(ModelFile.State.READY, s(true, true, false, true, false))
        assertEquals(ModelFile.State.READY, s(true, false, false, true, false)) // the adb-pushed file
        assertEquals(ModelFile.State.FAILED, s(true, true, false, false, true))
    }

    @Test fun bundledModelComesFirstThenPickedThenPushed() {
        val big = 2_580_000_000L
        assertEquals(ModelFile.Source.BUNDLED, ModelFile.source(big, picked = true, pushed = true))
        assertEquals(ModelFile.Source.PICKED, ModelFile.source(null, picked = true, pushed = true))
        assertEquals(ModelFile.Source.PUSHED, ModelFile.source(null, picked = false, pushed = true))
        assertEquals(ModelFile.Source.NONE, ModelFile.source(null, picked = false, pushed = false))
    }

    @Test fun aSmallBundledFileIsNotTheModel() {
        // build.sh's packing test uses a 50 MB dummy; the app must not try to load it.
        assertEquals(ModelFile.Source.PICKED, ModelFile.source(50L * 1024 * 1024, picked = true, pushed = false))
        assertEquals(ModelFile.Source.NONE, ModelFile.source(50L * 1024 * 1024, picked = false, pushed = false))
        assertEquals(ModelFile.Source.BUNDLED, ModelFile.source(ModelFile.MIN_BYTES, picked = false, pushed = false))
    }

    @Test fun bundledNameIsOneTheInstallerExtracts() {
        val n = ModelFile.BUNDLED_LIB
        assertTrue(n.startsWith("lib") && n.endsWith(".so"), n)
        assertTrue(n.all { it.isLetterOrDigit() || it in "._-" }, n)
    }
}
