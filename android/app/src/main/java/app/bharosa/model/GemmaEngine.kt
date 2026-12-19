package app.bharosa.model

import android.content.Context
import app.bharosa.core.model.GemmaPrompt
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ResponseFormat
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File

/**
 * Gemma 4 E2B on LiteRT-LM (com.google.ai.edge.litertlm:litertlm-android,
 * API as in google-ai-edge/LiteRT-LM kotlin/ at da131a9, 18 Dec 2026).
 *
 * The model file is not in the APK (2.58 GB). It is copied to the phone once,
 * from the Hugging Face repo litert-community/gemma-4-E2B-it-litert-lm:
 *   adb push gemma-4-E2B-it.litertlm /sdcard/Android/data/app.bharosa/files/models/
 * Bharosa never downloads it (no INTERNET permission); LiteRT-LM's ModelSync
 * downloader is not used.
 *
 * One fresh conversation per sentence (no memory between requests), greedy
 * decoding, and constrained JSON output (ResponseFormat.json with
 * GemmaPrompt.SCHEMA), at most 96 tokens. GPU first, CPU if the GPU fails.
 * The NPU path (Backend.NPU) needs the vendor's LiteRT NPU libraries and is
 * for the Final. Phone-only: never run on the cloud computer.
 */
class GemmaEngine(private val ctx: Context) : ModelEngine {
    @Volatile override var status: String = "not loaded"; private set
    @Volatile private var engine: Engine? = null
    override val ready get() = engine != null

    val file: File get() = File(ctx.getExternalFilesDir(null), "models/" + GemmaPrompt.FILE)

    override fun load(): Boolean {
        if (engine != null) return true
        val f = file
        if (!f.isFile) { status = "no model file at ${f.path}"; return false }
        status = "loading"
        for (backend in listOf<Backend>(Backend.GPU(), Backend.CPU())) {
            try {
                val e = Engine(EngineConfig(modelPath = f.path, backend = backend, cacheDir = ctx.cacheDir.path))
                e.initialize()
                engine = e
                status = "ready (${backend.name})"
                return true
            } catch (t: Throwable) {
                status = "failed on ${backend.name}: ${t.javaClass.simpleName}"
            }
        }
        return false
    }

    override fun ask(text: String): String? {
        val e = engine ?: return null
        return try {
            e.createConversation(ConversationConfig(
                systemInstruction = Contents.of(GemmaPrompt.SYSTEM),
                samplerConfig = SamplerConfig(topK = 1, temperature = 0.0, seed = 1),
                maxOutputToken = GemmaPrompt.MAX_OUTPUT_TOKENS,
                enableResponseFormat = true,
            )).use { c ->
                c.sendMessage(Contents.of(text), responseFormat = ResponseFormat.json(GemmaPrompt.SCHEMA)).toString()
            }
        } catch (t: Throwable) {
            status = "ask failed: ${t.javaClass.simpleName}"
            null
        }
    }

    override fun askWith(system: String, user: String, schema: String, maxTokens: Int): String? {
        val e = engine ?: return null
        return try {
            e.createConversation(ConversationConfig(
                systemInstruction = Contents.of(system),
                samplerConfig = SamplerConfig(topK = 1, temperature = 0.0, seed = 1),
                maxOutputToken = maxTokens,
                enableResponseFormat = true,
            )).use { c -> c.sendMessage(Contents.of(user), responseFormat = ResponseFormat.json(schema)).toString() }
        } catch (t: Throwable) {
            status = "step ask failed: ${t.javaClass.simpleName}"
            null
        }
    }

    override fun close() { engine?.close(); engine = null; status = "not loaded" }
}
