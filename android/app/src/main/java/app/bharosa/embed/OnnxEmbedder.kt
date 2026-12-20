package app.bharosa.embed

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import app.bharosa.core.embed.Embedder
import app.bharosa.core.embed.Vectors
import app.bharosa.core.embed.WordPiece
import java.io.File
import java.nio.LongBuffer

/**
 * A sentence-embedding model on ONNX Runtime (EmbedEngine says when it runs).
 * The text is tokenized by core's WordPiece (lower-cased only when the vocab
 * is uncased), run once, and the output pooled: a model that already outputs
 * "sentence_embedding" ([1, d]) is used as is, a last hidden state
 * ([1, tokens, d]) is mean-pooled over the attention mask, as
 * sentence-transformers does. Never touches the network.
 * Made by EmbedEngine by name, so a build without ONNX Runtime leaves this file out.
 */
class OnnxEmbedder(ctx: Context) : Embedder, AutoCloseable {
    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val session: OrtSession
    private val tok: WordPiece
    override val name: String

    init {
        val dir = EmbedEngine.dir(ctx)
        val vocab = File(dir, EmbedEngine.VOCAB).bufferedReader(Charsets.UTF_8).use { WordPiece.readVocab(it.lineSequence().toList().asSequence()) }
        tok = WordPiece(vocab, lowercase = WordPiece.looksUncased(vocab))
        session = env.createSession(File(dir, EmbedEngine.MODEL).path, OrtSession.SessionOptions())
        name = (File(dir, EmbedEngine.NAME).takeIf { it.isFile }?.readText()?.trim()?.take(40) ?: "sentence model") + " (ONNX)"
    }

    override fun embed(text: String): FloatArray? = try {
        val e = tok.encode(text)
        val shape = longArrayOf(1, e.ids.size.toLong())
        val inputs = LinkedHashMap<String, OnnxTensor>()
        try {
            val names = session.inputNames
            inputs[if ("input_ids" in names) "input_ids" else names.first()] = OnnxTensor.createTensor(env, LongBuffer.wrap(e.ids), shape)
            if ("attention_mask" in names) inputs["attention_mask"] = OnnxTensor.createTensor(env, LongBuffer.wrap(e.mask), shape)
            if ("token_type_ids" in names) inputs["token_type_ids"] = OnnxTensor.createTensor(env, LongBuffer.wrap(LongArray(e.ids.size)), shape)
            session.run(inputs).use { r ->
                val pooled = r.get("sentence_embedding").orElse(null)?.value
                pool(pooled ?: r.get(0).value, e.mask)
            }
        } finally { inputs.values.forEach { it.close() } }
    } catch (_: Exception) { null }

    @Suppress("UNCHECKED_CAST")
    private fun pool(out: Any?, mask: LongArray): FloatArray? {
        val batch = out as? Array<*> ?: return null
        return when (val first = batch.firstOrNull()) {
            is FloatArray -> Vectors.unit(first)
            is Array<*> -> Vectors.meanPool(first as Array<FloatArray>, mask)
            else -> null
        }
    }

    override fun close() { session.close() }
}
