package app.bharosa.core.embed

import app.bharosa.core.Matcher
import app.bharosa.core.Pick
import app.bharosa.core.Picker
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung

/** multilingual-e5-small's conventions and this rung's limits. */
object E5 {
    const val MODEL = "multilingual-e5-small"
    /** e5 wants a "query: " prefix on both sides of a sentence-to-sentence comparison (model card). */
    const val PREFIX = "query: "
    const val DIM = 384
    /**
     * Lowest cosine to the nearest example, and how far it must be ahead of
     * the best other recipe. e5's cosines sit high even for unrelated
     * sentences (the model card warns of this: scores cluster around 0.7 to
     * 1.0), so the floor is high. Not tuned on the real model: nothing here
     * can run it. Calibrate on the laptop with tests/requests.csv before
     * trusting this rung. // uncalibrated
     */
    const val MIN_SCORE = 0.86f
    const val MIN_MARGIN = 0.02f
}

/**
 * Ladder rung 2: the nearest example sentence by e5 embeddings
 * ([E5Examples]), for when the Gemma model isn't loaded (or gave no answer)
 * and the words are not ones the keyword matcher knows. [embed] returns an
 * L2-normalized sentence vector, or null when the embeddings model is not
 * there or failed; then this rung gives no answer and the keywords decide.
 *
 * Like the model rung it never overrides the keywords: a "don't", two
 * requests in one sentence, or a keyword match for another recipe leave it
 * to the keyword matcher. Slots come from the keyword matcher's readers
 * ([Matcher.slotsFor]).
 */
class EmbeddingPicker(
    private val embed: (String) -> FloatArray?,
    private val examples: Map<RecipeId, List<String>> = E5Examples.ALL,
    private val minScore: Float = E5.MIN_SCORE,
    private val minMargin: Float = E5.MIN_MARGIN,
) : Picker {
    override val rung = Rung.EMBEDDING

    @Volatile private var bank: List<Pair<RecipeId, FloatArray>>? = null

    /** Why the last sentence got no answer here, for the readout. */
    @Volatile var lastNote: String = ""; private set

    val ready: Boolean get() = bank != null

    /**
     * Embeds every example once (about 80 sentences; seconds on a phone, so
     * call it off the main thread after the embeddings model loads). False
     * if any example could not be embedded; the rung then stays off.
     */
    fun prepare(): Boolean {
        val out = ArrayList<Pair<RecipeId, FloatArray>>()
        for ((id, list) in examples) for (s in list) {
            val v = embed(E5.PREFIX + s) ?: return false
            out += id to v
        }
        bank = out
        return true
    }

    /** The nearest recipes, best first, with their best cosine; empty when not ready. */
    fun scores(text: String): List<Pair<RecipeId, Float>> {
        val b = bank ?: return emptyList()
        val q = embed(E5.PREFIX + text.trim()) ?: return emptyList()
        val best = LinkedHashMap<RecipeId, Float>()
        for ((id, v) in b) {
            val c = Vectors.cosine(q, v)
            if (c > (best[id] ?: Float.NEGATIVE_INFINITY)) best[id] = c
        }
        return best.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    override fun pick(text: String): Pick? {
        if (text.isBlank()) return none("nothing said")
        if (bank == null) return none("${E5.MODEL} not loaded")
        val kw = Matcher.read(text)
        if (kw.refused.isNotEmpty()) return none("has a 'don't': keywords decide")
        if (kw.matches.size > 1) return none("two requests: keywords decide")
        val ranked = scores(text)
        if (ranked.isEmpty()) return none("${E5.MODEL} gave no vector")
        val (id, top) = ranked[0]
        val second = ranked.getOrNull(1)?.second ?: -1f
        if (top < minScore) return none("${E5.MODEL} unsure: nearest $id at ${"%.2f".format(top)}")
        if (top - second < minMargin) return none("${E5.MODEL} torn: $id ${"%.2f".format(top)}, ${ranked[1].first} ${"%.2f".format(second)}")
        val k = kw.matches.singleOrNull()
        if (k != null && k.recipe != id) return none("${E5.MODEL} said $id, keywords said ${k.recipe}: keywords decide")
        val slots = LinkedHashMap<String, String>()
        if (k != null) slots.putAll(k.slots) else slots.putAll(Matcher.slotsFor(id, text))
        lastNote = ""
        return Pick(id, slots, rung, top.toDouble(), listOf(
            "${E5.MODEL} nearest $id (${"%.2f".format(top)}, next ${"%.2f".format(second)})",
            if (k != null) "keywords agree" else "keywords found nothing",
        ))
    }

    private fun none(why: String): Pick? { lastNote = why; return null }
}
