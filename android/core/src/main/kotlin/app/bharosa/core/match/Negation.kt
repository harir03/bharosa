package app.bharosa.core.match

/**
 * "Don't ask my son", "beta se mat poocho", "అడగకు", "don't read this": a
 * sentence that says NOT to do the thing. Used by the plain word checks that
 * sit outside the matcher (TrustedAsk, ReadWords), which have no refusal
 * rules of their own; "no" wins, so such a sentence starts nothing.
 * Words were written by the tester, not native speakers. // needs native check
 */
object Negation {
    private val DONT = listOf("dont", "never", "mat", "मत", "vaddu", "voddu", "vaddandi", "వద్దు", "వద్దండి",
        "adagaku", "pampaku", "chupinchaku", "choopinchaku", "cheppaku", "chadavaku", "chaduvaku",
        "అడగకు", "పంపకు", "చూపించకు", "చెప్పకు", "చదవకు").map(MoreWords::n).toSet()
    private val NAHI = listOf("nahi", "nahin", "नहीं", "नही").map(MoreWords::n).toSet()
    /** Verb stems that "nahi" before them refuses: "nahi poochna", "नहीं भेजना". */
    private val NAHI_VERBS = listOf("puch", "pooch", "padh", "bhej", "dikha", "bata", "पूछ", "पढ़", "भेज", "दिखा", "बता").map(MoreWords::n)

    fun saysDont(text: String): Boolean {
        val t = MoreWords.n(text).split(' ').filter { it.isNotEmpty() }
        return t.indices.any { i ->
            val w = t[i]
            w in DONT ||
                (w == "don" && t.getOrNull(i + 1) == "t") ||
                (w == "do" && t.getOrNull(i + 1) == "not") ||
                // Telugu's polite "please don't" and "-oddu" joined to the verb: adagakandi, అడగకండి, pampoddu, పంపొద్దు.
                (w.length >= 6 && w.all { it.code < 128 } && (w.endsWith("kandi") || w.endsWith("oddu"))) ||
                (w.length >= 4 && (w.endsWith("కండి") || w.endsWith("ొద్దు"))) ||
                (w in NAHI && t.getOrNull(i + 1)?.let { nx -> NAHI_VERBS.any { nx.startsWith(it) } } == true)
        }
    }
}
