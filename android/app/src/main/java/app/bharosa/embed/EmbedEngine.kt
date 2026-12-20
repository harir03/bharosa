package app.bharosa.embed

import android.content.Context
import app.bharosa.core.embed.Embedder
import app.bharosa.core.embed.EmbeddingPicker
import app.bharosa.core.embed.LoadingEmbedRung
import java.io.File

/**
 * Ladder rung 2 on the phone (core/embed/EmbeddingPicker). It runs only
 * when both are there:
 * - ONNX Runtime (com.microsoft.onnxruntime:onnxruntime-android, MIT, Maven
 *   Central) in the APK. The Gradle build has it compileOnly today, so it is
 *   not in the APK until it is switched to implementation in app/build.gradle.kts
 *   (about 36 MB more for arm64-v8a); the no-SDK APK leaves OnnxEmbedder out;
 * - a BERT-style (WordPiece vocab.txt) sentence model exported to ONNX, as
 *   model.onnx and vocab.txt in files/models/embed/ (adb push, as for Gemma).
 *   SentencePiece models (multilingual-e5, XLM-R) need a tokenizer Bharosa
 *   does not have yet.
 * Otherwise it reports "not available" with the reason, and the ladder goes
 * from the model straight to the keywords, as before. Phone-only, untested on a phone.
 */
object EmbedEngine {
    const val MODEL = "model.onnx"
    const val VOCAB = "vocab.txt"
    /** Optional one-line name for the readout ("LaBSE"). */
    const val NAME = "name.txt"

    @Volatile var status: String = "not checked"; private set

    fun dir(ctx: Context): File = File(ctx.getExternalFilesDir(null), "models/embed")

    fun runtimeInBuild(): Boolean = try {
        Class.forName("ai.onnxruntime.OrtEnvironment", false, EmbedEngine::class.java.classLoader); true
    } catch (_: Throwable) { false }

    /**
     * The rung for the ladder, loading its model on its own thread (no answer
     * until ready); null, with [status] saying why, when it can't run here.
     */
    fun rung(ctx: Context): LoadingEmbedRung? {
        if (!runtimeInBuild()) { status = "not available: ONNX Runtime is not in this build"; return null }
        val d = dir(ctx)
        if (!File(d, MODEL).isFile || !File(d, VOCAB).isFile) { status = "not available: no $MODEL and $VOCAB in ${d.path}"; return null }
        val rung = LoadingEmbedRung()
        status = "loading"
        val app = ctx.applicationContext
        Thread({
            status = try {
                val e = Class.forName("app.bharosa.embed.OnnxEmbedder").getConstructor(Context::class.java).newInstance(app) as Embedder
                val p = EmbeddingPicker(e)
                val n = p.prepare()
                if (n == 0) "failed: no example could be embedded" else { rung.picker = p; "ready: ${e.name}, $n example phrases" }
            } catch (t: Throwable) { "failed: ${(t.cause ?: t).javaClass.simpleName}" }
        }, "bharosa-embed").start()
        return rung
    }
}
