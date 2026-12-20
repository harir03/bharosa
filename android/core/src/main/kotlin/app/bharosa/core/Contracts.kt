package app.bharosa.core

/*
 * Shared contracts between the workers (matcher, recipes, app screen, voice).
 * Change a type here only through the overseer, so parallel branches still merge.
 */

/** The fallback ladder in stack.md: the first rung that answers wins. */
enum class Rung(val step: Int, val label: String) {
    MODEL(1, "on-device model"),
    EMBEDDING(2, "embedding picker"),
    KEYWORDS(3, "keyword matcher"),
    BUTTONS(4, "big-button list"),
}

/** What a picker chose for one request. `why` is shown on the readout. */
data class Pick(
    val recipe: RecipeId,
    val slots: Map<String, String>,
    val rung: Rung,
    val score: Double,
    val why: List<String> = emptyList(),
)

/** One rung of the ladder. Returns null when it cannot tell, never a guess. */
interface Picker {
    val rung: Rung
    fun pick(text: String): Pick?
}

/** Stages of one request, in the order the readout shows them. */
enum class Stage { HEARD, PICKED, DETECT, ASK, ANSWER, FIX, VERIFY, SPEAK, UNDO, INFO, ERROR }

/**
 * One line of the step readout and of files/steps.jsonl.
 * `ms` is how long the stage took. `cloudCalls` is Bharosa's network calls
 * since the app started, at the time of this line (flow/NetCalls: the cloud
 * AI's requests, its only network use since 20 Dec). It stays 0 while the
 * cloud AI is off; a rise between two lines shows a request went out.
 */
data class Step(
    val atMillis: Long,
    val stage: Stage,
    val text: String,
    val ms: Double? = null,
    val lang: String? = null,
    val cloudCalls: Int = 0,
) {
    /** One JSON object per line, no library needed (core has no dependencies). */
    fun toJsonLine(): String = buildString {
        append("{\"t\":").append(atMillis)
        append(",\"stage\":\"").append(stage.name).append('"')
        append(",\"text\":").append(jsonString(text))
        if (ms != null) append(",\"ms\":").append(String.format(java.util.Locale.US, "%.1f", ms))
        if (lang != null) append(",\"lang\":").append(jsonString(lang))
        append(",\"cloudCalls\":").append(cloudCalls)
        append('}')
    }

    companion object {
        fun jsonString(s: String): String = buildString {
            append('"')
            for (c in s) when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c == '\n' -> append("\\n")
                c == '\r' -> append("\\r")
                c == '\t' -> append("\\t")
                c.code < 0x20 -> append(String.format(java.util.Locale.US, "\\u%04x", c.code))
                else -> append(c)
            }
            append('"')
        }
    }
}
