package app.bharosa.core.flow

import app.bharosa.core.Step
import java.util.Locale

/**
 * Battery and heat, sampled at the start and end of every request, for the
 * "20 tasks back to back" run on slide 8. One sample per request is written
 * to files/steps.jsonl as a line with "meter":true, next to the Step lines.
 * Values are null when the phone did not report them.
 */
data class MeterSample(
    val atMillis: Long,
    val request: Int,
    val recipe: String?,
    val ending: String,
    val totalMs: Double,
    val batteryStart: Int?,
    val batteryEnd: Int?,
    val thermalStart: Int?,
    val thermalEnd: Int?,
    val tempCStart: Double?,
    val tempCEnd: Double?,
    /** The model's output tokens per second in this request, when a model answered (core/model/TokenRate). */
    val tokensPerSec: Double? = null,
    /** [tokensPerSec] counts estimated tokens (TokenCount.estimate), not ones the engine reported. */
    val tokensEstimated: Boolean = false,
    /** Bharosa's network calls (cloud AI requests, [NetCalls]) this request made, the model's read of the sentence included. */
    val cloudCalls: Int = 0,
) {
    fun toJsonLine(): String = buildString {
        append("{\"t\":").append(atMillis)
        append(",\"meter\":true")
        append(",\"request\":").append(request)
        append(",\"recipe\":").append(recipe?.let { Step.jsonString(it) } ?: "null")
        append(",\"ending\":").append(Step.jsonString(ending))
        append(",\"totalMs\":").append(fmt(totalMs))
        append(",\"batteryStart\":").append(batteryStart ?: "null")
        append(",\"batteryEnd\":").append(batteryEnd ?: "null")
        append(",\"thermalStart\":").append(thermalStart ?: "null")
        append(",\"thermalEnd\":").append(thermalEnd ?: "null")
        append(",\"tempCStart\":").append(tempCStart?.let { fmt(it) } ?: "null")
        append(",\"tempCEnd\":").append(tempCEnd?.let { fmt(it) } ?: "null")
        if (tokensPerSec != null) append(",\"tokPerSec\":").append(fmt(tokensPerSec)).append(",\"tokEstimate\":").append(tokensEstimated)
        append(",\"cloudCalls\":").append(cloudCalls)
        append('}')
    }

    private fun fmt(d: Double) = String.format(Locale.US, "%.1f", d)
}

/** Running totals over the samples since the app started (or since reset). */
class Meter {
    private val samples = mutableListOf<MeterSample>()

    fun add(s: MeterSample) { samples += s }
    fun reset() = samples.clear()
    val count get() = samples.size

    /** Battery points used from the first sample's start to the last sample's end; null if unknown. */
    fun batteryUsed(): Int? {
        val start = samples.firstOrNull()?.batteryStart ?: return null
        val end = samples.lastOrNull()?.batteryEnd ?: return null
        return start - end
    }

    fun peakThermal(): Int? = samples.flatMap { listOfNotNull(it.thermalStart, it.thermalEnd) }.maxOrNull()
    fun peakTempC(): Double? = samples.flatMap { listOfNotNull(it.tempCStart, it.tempCEnd) }.maxOrNull()

    /** Average model speed over the requests a model answered, and whether any figure was an estimate; null when none. */
    fun averageTokensPerSec(): Pair<Double, Boolean>? {
        val rated = samples.filter { it.tokensPerSec != null }
        if (rated.isEmpty()) return null
        return rated.sumOf { it.tokensPerSec!! } / rated.size to rated.any { it.tokensEstimated }
    }

    /** Average request time in ms over the samples. */
    fun averageMs(): Double? = if (samples.isEmpty()) null else samples.sumOf { it.totalMs } / samples.size

    /** "Run: 20 requests · battery used 2% · peak heat light (36.5 °C) · average 1.20 s" */
    fun summary(): String = buildString {
        append("Run: ").append(count).append(if (count == 1) " request" else " requests")
        append("  ·  battery used ").append(batteryUsed()?.let { "$it%" } ?: "?")
        append("  ·  peak heat ").append(peakThermal()?.let { thermalName(it) } ?: "?")
        peakTempC()?.let { append(String.format(Locale.US, " (%.1f °C)", it)) }
        averageMs()?.let { append("  ·  average ").append(Readout.millis(it)) }
        averageTokensPerSec()?.let { (r, est) ->
            append(String.format(Locale.US, "  ·  model %.1f tok/s", r)).append(if (est) " (estimate)" else "")
        }
    }

    companion object {
        /** Names for PowerManager.THERMAL_STATUS_* (0 NONE … 6 SHUTDOWN), from the Android docs. */
        fun thermalName(status: Int): String = when (status) {
            0 -> "normal"
            1 -> "light"
            2 -> "moderate"
            3 -> "SEVERE"
            4 -> "CRITICAL"
            5 -> "EMERGENCY"
            6 -> "SHUTDOWN"
            else -> "unknown ($status)"
        }
    }
}
