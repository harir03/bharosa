package app.bharosa.core.embed

import app.bharosa.core.Matcher
import app.bharosa.core.MultiPicker
import app.bharosa.core.Pick
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung

/**
 * Ladder rung 2 (stack.md 2a, issue #8): a sentence-embedding picker
 * between the model and the keywords. The sentence is turned into a vector
 * by an [Embedder] and compared, by cosine, with example phrases for every
 * recipe ([EmbedExamples], in Telugu, Hindi and English, script and Roman).
 * It answers only when the best recipe is above [threshold] AND beats the
 * best other recipe by [margin]; otherwise it says nothing and the keywords
 * get their turn, so the ladder always falls through to keywords.
 *
 * Like the model rung it never acts and keeps the tested keyword matcher in
 * charge where it is strong: a sentence with a "don't" or with two requests
 * goes to the keywords, and when the keywords found one recipe and the
 * nearest example is another, the keywords decide. When the two agree, the
 * keywords' slots are used; when the keywords found nothing, the matcher's
 * slot readers still fill what they can ([Matcher.slotsFor]).
 *
 * Pure Kotlin; the app supplies the embedder (an ONNX model when its file and
 * ONNX Runtime are on the phone). Tested on the JVM with a fake embedder.
 */
interface Embedder {
    /** For the readout: "LaBSE (ONNX)". */
    val name: String
    /** The sentence's vector, or null when it cannot (model not loaded, failure). Any length; compared by cosine. */
    fun embed(text: String): FloatArray?
}

object Vectors {
    fun cosine(a: FloatArray, b: FloatArray): Double {
        if (a.size != b.size || a.isEmpty()) return 0.0
        var dot = 0.0; var na = 0.0; var nb = 0.0
        for (i in a.indices) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i] }
        return if (na == 0.0 || nb == 0.0) 0.0 else dot / (Math.sqrt(na) * Math.sqrt(nb))
    }

    /** The vector scaled to length 1 (unchanged when it is all zeros). */
    fun unit(v: FloatArray): FloatArray {
        var n = 0.0
        for (x in v) n += x * x
        if (n == 0.0) return v
        val s = (1.0 / Math.sqrt(n)).toFloat()
        return FloatArray(v.size) { v[it] * s }
    }

    /**
     * Mean pooling of token vectors over the tokens whose mask is 1, then
     * length 1: how sentence-transformers turns a BERT-style model's last
     * hidden state into one sentence vector.
     */
    fun meanPool(tokens: Array<FloatArray>, mask: LongArray): FloatArray {
        val d = tokens.firstOrNull()?.size ?: return FloatArray(0)
        val out = FloatArray(d)
        var n = 0
        for (i in tokens.indices) {
            if (mask.getOrElse(i) { 0L } == 0L) continue
            n++
            for (k in 0 until d) out[k] += tokens[i][k]
        }
        if (n > 0) for (k in 0 until d) out[k] /= n
        return unit(out)
    }
}

class EmbeddingPicker(
    private val embedder: Embedder,
    private val examples: Map<RecipeId, List<String>> = EmbedExamples.ALL,
    val threshold: Double = THRESHOLD,
    val margin: Double = MARGIN,
) : MultiPicker {
    override val rung = Rung.EMBEDDING

    companion object {
        /**
         * Starting values, not tuned on a phone or on elders' speech: cosine of a
         * paraphrase is usually 0.75 or more for multilingual sentence models, and
         * an unrelated sentence below 0.5. Tune on tests/requests.csv once a model runs.
         */
        const val THRESHOLD = 0.72
        const val MARGIN = 0.05
    }

    /** Example vectors, made once ([prepare]); empty until then. */
    @Volatile private var vectors: List<Pair<RecipeId, FloatArray>> = emptyList()
    /** Why the last sentence got no answer, for the readout. */
    @Volatile var lastNote: String = ""; private set

    val ready: Boolean get() = vectors.isNotEmpty()

    /** Embeds every example once. Seconds on a phone: call off the main thread. Returns how many were embedded. */
    fun prepare(): Int {
        if (vectors.isNotEmpty()) return vectors.size
        val out = ArrayList<Pair<RecipeId, FloatArray>>()
        for ((id, phrases) in examples) for (p in phrases) embedder.embed(p)?.let { out += id to Vectors.unit(it) }
        vectors = out
        return out.size
    }

    /** The best score per recipe for [v], best first. */
    fun scores(v: FloatArray): List<Pair<RecipeId, Double>> {
        val u = Vectors.unit(v)
        return vectors.groupBy({ it.first }, { Vectors.cosine(u, it.second) })
            .map { (id, ss) -> id to ss.max() }.sortedByDescending { it.second }
    }

    override fun pick(text: String): Pick? {
        if (!ready && prepare() == 0) return none("${embedder.name}: no example could be embedded")
        val kw = Matcher.read(text)
        if (kw.refused.isNotEmpty()) return none("has a 'don't': keywords decide")
        if (kw.matches.size > 1) return none("two requests: keywords decide")
        val v = embedder.embed(text) ?: return none("${embedder.name} gave no vector")
        val ranked = scores(v)
        val (best, s1) = ranked.firstOrNull() ?: return none("no examples")
        val s2 = ranked.getOrNull(1)?.second ?: 0.0
        val near = "nearest $best ${fmt(s1)}" + (ranked.getOrNull(1)?.let { ", next ${it.first} ${fmt(it.second)}" } ?: "")
        if (s1 < threshold) return none("$near: below ${fmt(threshold)}")
        if (s1 - s2 < margin) return none("$near: margin under ${fmt(margin)}")
        val k = kw.matches.singleOrNull()
        if (k != null && k.recipe != best) return none("$near; keywords said ${k.recipe}: keywords decide")
        lastNote = ""
        val slots = k?.slots ?: Matcher.slotsFor(best, text)
        return Pick(best, slots, rung, s1, listOf("${embedder.name}: $near", if (k != null) "keywords agree" else "keywords found nothing"))
    }

    override fun pickAll(text: String): List<Pick> = listOfNotNull(pick(text))

    private fun none(why: String): Pick? { lastNote = why; return null }
    private fun fmt(d: Double) = String.format(java.util.Locale.US, "%.2f", d)
}

/**
 * The embedding rung while its model loads on another thread: it gives no
 * answer (so the keywords get their turn) until [picker] is set and ready.
 */
class LoadingEmbedRung : MultiPicker {
    override val rung = Rung.EMBEDDING
    @Volatile var picker: EmbeddingPicker? = null

    override fun pick(text: String): Pick? = picker?.takeIf { it.ready }?.pick(text)
    override fun pickAll(text: String): List<Pick> = listOfNotNull(pick(text))
}
