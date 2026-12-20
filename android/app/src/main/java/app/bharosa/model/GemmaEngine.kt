package app.bharosa.model

import android.content.Context
import app.bharosa.core.model.GemmaPrompt
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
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
 * The model file is not in the APK. It comes from the Hugging Face repo
 * litert-community/gemma-4-E2B-it-litert-lm, either pushed once with
 *   adb push gemma-4-E2B-it.litertlm /sdcard/Android/data/app.bharosa/files/models/
 * or downloaded in the browser and picked in the menu (Gemma model,
 * PickedModel). EngineConfig takes a path only, so a picked file is opened
 * as /proc/self/fd/N of a descriptor kept open while the engine lives (not
 * yet run on a phone). Bharosa never downloads it (no INTERNET permission);
 * LiteRT-LM's ModelSync downloader is not used.
 *
 * One fresh conversation per sentence (no memory between requests), greedy
 * decoding, and constrained JSON output (ResponseFormat.json with
 * GemmaPrompt.SCHEMA), at most 96 tokens. GPU first, CPU if the GPU fails.
 * The NPU path (Backend.NPU) needs the vendor's LiteRT NPU libraries and is
 * for the Final. Phone-only: never run on the cloud computer.
 *
 * Photos (askImage, for the camera explain): the vision encoder runs only
 * when EngineConfig.visionBackend is set (LiteRT-LM kotlin/java/com/google/
 * ai/edge/litertlm/Config.kt:187-215 at 79938c8, 18 Dec 2026: "If null,
 * vision executor will not be initialized"). load() tries the model with
 * its vision encoder first (GPU, then CPU, as docs/api/kotlin/
 * getting_started.md:367-390 shows), and falls back to text only, so a
 * model file without vision still loads; [sees] says which one ran.
 */
class GemmaEngine(private val ctx: Context) : ModelEngine {
    @Volatile override var status: String = "not loaded"; private set
    @Volatile private var engine: Engine? = null
    override val ready get() = engine != null

    val file: File get() = File(ctx.getExternalFilesDir(null), "models/" + GemmaPrompt.FILE)
    /** The picked file's descriptor, open while the engine uses its /proc/self/fd path. */
    private var picked: android.os.ParcelFileDescriptor? = null

    @Volatile private var vision = false
    override val sees get() = engine != null && vision

    /**
     * One call into the engine at a time (review, 20 Dec): the screen check asks
     * from its own threads (access/ScreenCheck) while a screen's model thread may
     * ask, load or close, and LiteRT-LM's Engine is not documented as safe for
     * that; a close during an ask would free the native engine under it. Same
     * rule as NativeGemmaEngine's lock.
     */
    private val lock = Any()

    /** LiteRT-LM's Kotlin API hands back the reply text only, so the token count is TokenCount's estimate. */
    @Volatile override var lastRate: app.bharosa.core.model.TokenRate? = null; private set

    private fun timed(reply: () -> String): String {
        val t0 = System.nanoTime()
        val out = reply()
        lastRate = app.bharosa.core.model.TokenRate.of(out, (System.nanoTime() - t0) / 1e6,
            "${GemmaPrompt.MODEL} (on phone)", atMillis = System.currentTimeMillis())
        return out
    }

    override fun load(): Boolean = synchronized(lock) { loadLocked() }

    private fun loadLocked(): Boolean {
        if (engine != null) return true
        val f = file
        val path = if (f.isFile) f.path else {
            picked?.close()
            picked = PickedModel(ctx).open()
            picked?.let { "/proc/self/fd/${it.fd}" }
        }
        if (path == null) { status = "no model file: pick it in the menu (Gemma model) or push it to ${f.path}"; return false }
        status = "loading"
        // With the vision encoder first (one photo at a time), then text only. Audio is never started.
        val tries = listOf<Pair<Backend, Backend?>>(Backend.GPU() to Backend.GPU(), Backend.CPU() to Backend.CPU(), Backend.GPU() to null, Backend.CPU() to null)
        for ((backend, eyes) in tries) {
            try {
                val e = Engine(EngineConfig(modelPath = path, backend = backend, visionBackend = eyes,
                    maxNumImages = if (eyes != null) 1 else null, cacheDir = ctx.cacheDir.path))
                e.initialize()
                engine = e
                vision = eyes != null
                status = "ready (${backend.name}${if (vision) ", sees photos" else ", text only"})"
                return true
            } catch (t: Throwable) {
                status = "failed on ${backend.name}${if (eyes != null) " with vision" else ""}: ${t.javaClass.simpleName}"
            }
        }
        picked?.close(); picked = null
        return false
    }

    override fun ask(text: String): String? = synchronized(lock) {
        val e = engine ?: return null
        return try {
            e.createConversation(ConversationConfig(
                systemInstruction = Contents.of(GemmaPrompt.SYSTEM),
                samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0, seed = 1),
                maxOutputToken = GemmaPrompt.MAX_OUTPUT_TOKENS,
                enableResponseFormat = true,
            )).use { c ->
                timed { c.sendMessage(Contents.of(text), responseFormat = ResponseFormat.json(GemmaPrompt.SCHEMA)).toString() }
            }
        } catch (t: Throwable) {
            status = "ask failed: ${t.javaClass.simpleName}"
            null
        }
    }

    override fun askWith(system: String, user: String, schema: String, maxTokens: Int): String? = synchronized(lock) {
        val e = engine ?: return null
        return try {
            e.createConversation(ConversationConfig(
                systemInstruction = Contents.of(system),
                samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0, seed = 1),
                maxOutputToken = maxTokens,
                enableResponseFormat = true,
            )).use { c -> timed { c.sendMessage(Contents.of(user), responseFormat = ResponseFormat.json(schema)).toString() } }
        } catch (t: Throwable) {
            status = "step ask failed: ${t.javaClass.simpleName}"
            null
        }
    }

    /**
     * One photo and one question, plain text back (no JSON constraint). The image goes in
     * as Content.ImageBytes before the text, as LiteRT-LM's Message.kt:315-339 (sealed
     * class Content: Text, ImageBytes(bytes: ByteArray), ImageFile) and Contents.of(vararg
     * Content) at Message.kt:147 define it, sent with Conversation.sendMessage(contents, …,
     * maxOutputToken, …) at Conversation.kt:216-226 (79938c8).
     */
    override fun askImage(system: String, user: String, jpeg: ByteArray, maxTokens: Int): String? = synchronized(lock) {
        val e = engine ?: return null
        if (!vision) return null
        return try {
            e.createConversation(ConversationConfig(
                systemInstruction = Contents.of(system),
                samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0, seed = 1),
                maxOutputToken = maxTokens,
            )).use { c -> timed { c.sendMessage(Contents.of(Content.ImageBytes(jpeg), Content.Text(user)), maxOutputToken = maxTokens).toString() } }
        } catch (t: Throwable) {
            status = "photo ask failed: ${t.javaClass.simpleName}"
            null
        }
    }

    override fun close() = synchronized(lock) {
        engine?.close(); engine = null; vision = false; status = "not loaded"
        picked?.close(); picked = null
    }
}
