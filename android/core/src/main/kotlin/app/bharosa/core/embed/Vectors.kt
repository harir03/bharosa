package app.bharosa.core.embed

import kotlin.math.sqrt

/** The vector maths of the embeddings rung: e5's pooling and cosine similarity. */
object Vectors {
    /**
     * Mean of the token vectors where [mask] is 1, as multilingual-e5-small's
     * model card pools last_hidden_state; [hidden] is one sentence,
     * [tokens] rows of [dim] floats, row-major.
     */
    fun meanPool(hidden: FloatArray, tokens: Int, dim: Int, mask: IntArray): FloatArray {
        require(hidden.size == tokens * dim) { "hidden has ${hidden.size} floats, expected ${tokens * dim}" }
        require(mask.size == tokens) { "mask has ${mask.size} entries, expected $tokens" }
        val out = FloatArray(dim)
        var n = 0
        for (t in 0 until tokens) {
            if (mask[t] == 0) continue
            n++
            val base = t * dim
            for (d in 0 until dim) out[d] += hidden[base + d]
        }
        if (n > 0) for (d in 0 until dim) out[d] /= n
        return out
    }

    /** The vector scaled to length 1 (all zeros stays all zeros). */
    fun normalize(v: FloatArray): FloatArray {
        var s = 0.0
        for (x in v) s += x * x
        val len = sqrt(s)
        if (len == 0.0) return v.copyOf()
        return FloatArray(v.size) { (v[it] / len).toFloat() }
    }

    fun cosine(a: FloatArray, b: FloatArray): Float {
        require(a.size == b.size) { "sizes differ: ${a.size} and ${b.size}" }
        var dot = 0.0; var na = 0.0; var nb = 0.0
        for (i in a.indices) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i] }
        if (na == 0.0 || nb == 0.0) return 0f
        return (dot / (sqrt(na) * sqrt(nb))).toFloat()
    }
}
