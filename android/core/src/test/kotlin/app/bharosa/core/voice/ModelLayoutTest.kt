package app.bharosa.core.voice

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelLayoutTest {

    private fun ok(d: Detection) = assertIs<Detection.Ok>(d).files
    private fun problem(d: Detection) = assertIs<Detection.Problem>(d).reason

    @Test fun singleCtcModel() {
        val f = ok(detectAsrFiles(listOf("tokens.txt", "model.int8.onnx", "README.md")))
        assertEquals(AsrKind.NEMO_CTC, f.kind)
        assertEquals("model.int8.onnx", f.model)
        assertEquals("tokens.txt", f.tokens)
    }

    @Test fun int8WinsOverFloat() {
        val f = ok(detectAsrFiles(listOf("tokens.txt", "model.onnx", "model.int8.onnx")))
        assertEquals("model.int8.onnx", f.model)
    }

    @Test fun twoInt8FilesAreAProblemNotAGuess() {
        // The Hindi repo has an all-int8 file and a MatMul-only int8 file; we must not pick one silently.
        val why = problem(detectAsrFiles(listOf("tokens.txt", "model.int8.onnx", "model.matmul-int8.onnx")))
        assertTrue("several" in why && "model.properties" in why, why)
    }

    @Test fun transducerSet() {
        val f = ok(detectAsrFiles(listOf("tokens.txt", "encoder.int8.onnx", "decoder.onnx", "joiner.int8.onnx")))
        assertEquals(AsrKind.NEMO_TRANSDUCER, f.kind)
        assertEquals("encoder.int8.onnx", f.encoder)
        assertEquals("decoder.onnx", f.decoder)
        assertEquals("joiner.int8.onnx", f.joiner)
        assertEquals("nemo_transducer", f.kind.sherpaModelType)
    }

    @Test fun incompleteTransducer() {
        val why = problem(detectAsrFiles(listOf("tokens.txt", "encoder.onnx", "decoder.onnx")))
        assertTrue("joiner" in why, why)
    }

    @Test fun noTokensNoOnnx() {
        assertTrue("tokens.txt" in problem(detectAsrFiles(listOf("model.onnx"))))
        assertTrue(".onnx" in problem(detectAsrFiles(listOf("tokens.txt"))))
    }

    @Test fun manifestNamesTheModel() {
        val names = listOf("tokens.txt", "a.int8.onnx", "b.int8.onnx")
        val f = ok(detectAsrFiles(names, mapOf("type" to "ctc", "model" to "b.int8.onnx")))
        assertEquals("b.int8.onnx", f.model)
        val why = problem(detectAsrFiles(names, mapOf("type" to "ctc", "model" to "c.onnx")))
        assertTrue("c.onnx" in why, why)
        assertTrue("type=rnnt" in problem(detectAsrFiles(names, mapOf("type" to "rnnt"))))
    }

    @Test fun sizesFromManifest() {
        val files = AsrFiles(AsrKind.NEMO_CTC, "tokens.txt", model = "m.onnx")
        val sizes = mapOf("tokens.txt" to 10L, "m.onnx" to 500L)
        assertNull(checkSizes(files, { sizes.getValue(it) }, mapOf("size.m.onnx" to "500")))
        val short = checkSizes(files, { sizes.getValue(it) }, mapOf("size.m.onnx" to "900"))
        assertTrue(short != null && "expected 900" in short, short)
        assertTrue("empty" in checkSizes(files, { if (it == "m.onnx") 0L else 10L }, emptyMap())!!)
    }

    // ---- on real folders ----

    private val tmp: File = Files.createTempDirectory("bharosa-models").toFile()
    @AfterTest fun clean() { tmp.deleteRecursively() }

    private fun put(path: String, bytes: Int = 8) = File(tmp, path).apply { parentFile.mkdirs(); writeBytes(ByteArray(bytes) { 1 }) }

    @Test fun findsPushedModelFirst() {
        val external = File(tmp, "ext/models"); val internal = File(tmp, "int/models")
        put("int/models/asr-hi/tokens.txt"); put("int/models/asr-hi/model.int8.onnx")
        put("ext/models/asr-hi/tokens.txt"); put("ext/models/asr-hi/model.int8.onnx")
        File(tmp, "ext/models/asr-hi/model.properties").writeText("name=IndicConformer hi int8\nsize.model.int8.onnx=8\n")
        val found = assertIs<AsrLookup.Found>(ModelStore.findAsr(listOf(external, internal), "hi"))
        assertTrue(found.dir.path.contains("ext"))
        assertEquals("IndicConformer hi int8", found.label)
        assertEquals(80, found.featureDim)
        assertIs<AsrLookup.Missing>(ModelStore.findAsr(listOf(external, internal), "te"))
    }

    @Test fun truncatedPushIsRefused() {
        val root = File(tmp, "models")
        put("models/asr-te/tokens.txt"); put("models/asr-te/model.int8.onnx", bytes = 4)
        File(tmp, "models/asr-te/model.properties").writeText("size.model.int8.onnx=659000000\nfeature_dim=128\n")
        val miss = assertIs<AsrLookup.Missing>(ModelStore.findAsr(listOf(root), "te"))
        assertTrue("push it again" in miss.reason, miss.reason)
    }

    @Test fun featureDimOverride() {
        val root = File(tmp, "models")
        put("models/asr-en/tokens.txt"); put("models/asr-en/model.onnx")
        File(tmp, "models/asr-en/model.properties").writeText("feature_dim=128\n")
        assertEquals(128, assertIs<AsrLookup.Found>(ModelStore.findAsr(listOf(root), "en")).featureDim)
        File(tmp, "models/asr-en/model.properties").writeText("feature_dim=nonsense\n")
        assertEquals(80, assertIs<AsrLookup.Found>(ModelStore.findAsr(listOf(root), "en")).featureDim)
    }

    @Test fun loadingMarkerCount() {
        val m = File(tmp, "asr-hi/.loading")
        assertEquals(0, ModelStore.unfinishedLoads(m))
        put("asr-hi/.loading"); m.writeText("2\n")
        assertEquals(2, ModelStore.unfinishedLoads(m))
        m.writeText("old text")
        assertEquals(1, ModelStore.unfinishedLoads(m))
    }

    @Test fun vadFile() {
        val root = File(tmp, "models")
        assertNull(ModelStore.findVad(listOf(root)))
        put("models/vad/silero_vad.onnx")
        assertEquals(ModelLayout.VAD_FILE, ModelStore.findVad(listOf(root))?.name)
    }
}
