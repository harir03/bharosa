package app.bharosa.core.model

import java.util.Locale

/**
 * How fast the model wrote its last reply, for the readout and the meter:
 * output tokens divided by the seconds the reply took.
 *
 * Neither LiteRT-LM engine in this app gets a token count back from the
 * library today, so the count is [TokenCount.estimate] of the reply text and
 * the figure is labelled "estimate". The seconds are the whole call (reading
 * the prompt and writing the reply), so the figure is lower than the
 * decode speed a benchmark reports. When an engine does get a count (the
 * cloud endpoint may send one), [estimated] is false.
 */
data class TokenRate(
    val outputTokens: Int,
    val seconds: Double,
    /** True when [outputTokens] is [TokenCount.estimate], not a count the engine reported. */
    val estimated: Boolean,
    /** Which engine: "Gemma 4 E2B (on phone)", "Gemini (cloud, includes network time)". */
    val source: String,
    /** Wall clock when the reply ended. */
    val atMillis: Long = 0L,
) {
    val perSecond: Double? get() = if (seconds > 0 && outputTokens > 0) outputTokens / seconds else null

    /** "18.4 tok/s (estimate)", or null when there is nothing to show. */
    fun label(): String? = perSecond?.let {
        String.format(Locale.US, "%.1f tok/s", it) + if (estimated) " (estimate)" else ""
    }

    companion object {
        /**
         * The rate for one reply: [reported] tokens when the engine gave a
         * count, else the estimate of [reply]. Null when there was no reply or no time.
         */
        fun of(reply: String?, ms: Double, source: String, reported: Int? = null, atMillis: Long = 0L): TokenRate? {
            if (reply.isNullOrEmpty() || ms <= 0) return null
            val n = reported?.takeIf { it > 0 } ?: TokenCount.estimate(reply)
            return TokenRate(n, ms / 1000.0, reported == null || reported <= 0, source, atMillis)
        }
    }
}

/**
 * The documented estimate of a reply's token count, used when the engine
 * reports none: about 4 characters per token for ASCII text (English and the
 * JSON the model answers with) and about 2.5 per token for other scripts
 * (Telugu and Devanagari split into more pieces in Gemma's tokenizer), at
 * least 1. It is a rough guide for the readout, not a measurement.
 */
object TokenCount {
    const val ASCII_CHARS_PER_TOKEN = 4.0
    const val OTHER_CHARS_PER_TOKEN = 2.5

    fun estimate(text: String): Int {
        if (text.isEmpty()) return 0
        var ascii = 0; var other = 0
        for (c in text) when {
            c.isWhitespace() -> Unit
            c.code < 128 -> ascii++
            else -> other++   // vowel signs and other marks count too
        }
        return maxOf(1, Math.ceil(ascii / ASCII_CHARS_PER_TOKEN + other / OTHER_CHARS_PER_TOKEN).toInt())
    }

    /**
     * An output token count in a JSON reply, when it has one: "outputTokens",
     * "usage.outputTokens"/"usage.completion_tokens", or Gemini's
     * "usageMetadata.candidatesTokenCount". Null when absent.
     */
    fun reported(body: String?): Int? {
        val o = (runCatching { Json.parse(body ?: return null) }.getOrNull() as? Map<*, *>) ?: return null
        fun n(v: Any?) = (v as? Double)?.takeIf { it >= 1 && it == Math.floor(it) }?.toInt()
        n(o["outputTokens"])?.let { return it }
        (o["usage"] as? Map<*, *>)?.let { u -> (n(u["outputTokens"]) ?: n(u["completion_tokens"]) ?: n(u["output_tokens"]))?.let { return it } }
        (o["usageMetadata"] as? Map<*, *>)?.let { u -> n(u["candidatesTokenCount"])?.let { return it } }
        return null
    }
}
