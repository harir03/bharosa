package app.bharosa.core

/**
 * The fallback ladder in stack.md section 2a: try each rung in order, the
 * first that answers wins, and a null answer means the app shows the
 * big-button list (Rung.BUTTONS). Pure Kotlin, so it is tested on the JVM.
 *
 * Rungs built today: KEYWORDS (KeywordPicker below). MODEL (Qwen3 on the
 * NPU, then CPU) and EMBEDDING (multilingual-e5-small, issue #8 default)
 * plug in later as more Picker objects; they need model files that are not
 * on the build machine, so they are not written here.
 */

/** A picker that can also return several requests heard in one sentence. */
interface MultiPicker : Picker {
    fun pickAll(text: String): List<Pick>
}

/** Rung 3: the keyword matcher, no model, about 0 ms. */
class KeywordPicker : MultiPicker {
    override val rung = Rung.KEYWORDS

    override fun pick(text: String): Pick? = Matcher.match(text)?.let(::toPick)

    override fun pickAll(text: String): List<Pick> = Matcher.matchAll(text).map(::toPick)

    private fun toPick(m: Match) = Pick(
        recipe = m.recipe,
        slots = m.slots,
        rung = rung,
        score = m.score.toDouble(),
        why = m.matched.map { "heard \"$it\"" },
    )
}

class Ladder(
    pickers: List<Picker>,
    /** Rungs skipped when the phone is hot (THERMAL_STATUS_SEVERE or above). */
    private val hotSkips: Set<Rung> = setOf(Rung.MODEL),
) {
    /** Rungs are always tried in ladder order, whatever order they were given in. */
    val pickers: List<Picker> = pickers.sortedBy { it.rung.step }

    /** What happened on one rung, for the step readout. */
    data class Attempt(
        val rung: Rung,
        val outcome: Outcome,
        val ms: Double,
        val note: String? = null,
    )

    enum class Outcome { ANSWERED, NO_ANSWER, SKIPPED_HOT, FAILED }

    /** `picks` empty means: show the big-button list (`rung` is then BUTTONS). */
    data class Result(val picks: List<Pick>, val attempts: List<Attempt>) {
        val pick: Pick? get() = picks.firstOrNull()
        val rung: Rung get() = pick?.rung ?: Rung.BUTTONS
    }

    /** The one best request, or null for the big-button list. */
    fun pick(text: String, hot: Boolean = false): Pick? = run(text, hot, all = false).pick

    /** Every request heard in one sentence, in order; empty for the big-button list. */
    fun pickAll(text: String, hot: Boolean = false): List<Pick> = run(text, hot, all = true).picks

    /**
     * Tries the rungs in order and records each attempt. A picker that
     * throws (a model that crashed or ran out of memory) counts as no answer,
     * so the next rung still gets its turn and the demo never breaks.
     */
    fun run(text: String, hot: Boolean = false, all: Boolean = false): Result {
        val attempts = mutableListOf<Attempt>()
        for (p in pickers) {
            if (hot && p.rung in hotSkips) {
                attempts += Attempt(p.rung, Outcome.SKIPPED_HOT, 0.0, "phone hot")
                continue
            }
            val t0 = System.nanoTime()
            val got = try {
                if (all) pickAllWith(p, text) else listOfNotNull(p.pick(text))
            } catch (e: Exception) {
                attempts += Attempt(p.rung, Outcome.FAILED, ms(t0), e.javaClass.simpleName)
                continue
            }
            if (got.isNotEmpty()) {
                attempts += Attempt(p.rung, Outcome.ANSWERED, ms(t0))
                return Result(got, attempts)
            }
            attempts += Attempt(p.rung, Outcome.NO_ANSWER, ms(t0))
        }
        return Result(emptyList(), attempts)
    }

    /**
     * A picker that only knows single requests (the Picker contract) gets
     * the sentence clause by clause, with the same rule as Matcher.matchAll:
     * only Do recipes are combined; otherwise the whole sentence is asked once.
     */
    private fun pickAllWith(p: Picker, text: String): List<Pick> {
        if (p is MultiPicker) return p.pickAll(text)
        val clauses = Matcher.clauses(text)
        if (clauses.size > 1) {
            val found = clauses.mapNotNull { p.pick(it) }
                .filter { it.recipe.kind == RecipeId.Kind.DO }
                .distinctBy { it.recipe to it.slots }
            if (found.size >= 2) return found
        }
        return listOfNotNull(p.pick(text))
    }

    private fun ms(t0: Long) = (System.nanoTime() - t0) / 1_000_000.0

    companion object {
        /** The ladder that runs today: keywords only, then the big-button list. */
        fun keywordsOnly() = Ladder(listOf(KeywordPicker()))
    }
}
