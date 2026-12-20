package app.bharosa.core.ui

import app.bharosa.core.Stage
import app.bharosa.core.Step
import app.bharosa.core.flow.Readout
import java.util.Locale

/**
 * The Done screen's collapsible "Details": one label and value per row, for a
 * helper or a judge. Built from the finished request's steps and the phone
 * readings taken at its start and end.
 */
object TaskDetails {

    data class Row(val label: String, val value: String)

    data class Inputs(
        val steps: List<Step>,
        val totalMs: Double,
        val batteryStart: Int?,
        val batteryEnd: Int?,
        val tempCStart: Double?,
        val tempCEnd: Double?,
        val ram: Readout.Ram?,
        /** Requests that went over the internet for this task (the cloud AI); 0 on the phone. */
        val networkCalls: Int,
        /** "Gemma 4 E2B on this phone", "Gemini (cloud AI)" or "Keywords". */
        val answeredBy: String,
        /** Measured decode speed, when the engine reports one. */
        val tokensPerSecond: Double?,
        /** [tokensPerSecond] counts estimated tokens (core/model/TokenRate), not ones the engine reported. */
        val tokensEstimated: Boolean = false,
    )

    /** Total ms per stage, in the order the stages first happened; stages with no time are left out. */
    fun stageTimes(steps: List<Step>): List<Pair<Stage, Double>> {
        val sums = LinkedHashMap<Stage, Double>()
        for (s in steps) { val ms = s.ms ?: continue; sums[s.stage] = (sums[s.stage] ?: 0.0) + ms }
        return sums.entries.map { it.key to it.value }
    }

    fun rows(i: Inputs): List<Row> = buildList {
        add(Row("TOTAL", Readout.millis(i.totalMs)))
        for ((stage, ms) in stageTimes(i.steps)) add(Row(stage.name, Readout.millis(ms)))
        add(Row("BATTERY", when {
            i.batteryStart != null && i.batteryEnd != null -> "${i.batteryStart}% → ${i.batteryEnd}%"
            i.batteryEnd != null -> "${i.batteryEnd}%"
            else -> "?"
        }))
        add(Row("HEAT", listOfNotNull(i.tempCStart, i.tempCEnd).let { t ->
            when (t.size) { 2 -> String.format(Locale.US, "%.1f → %.1f °C", t[0], t[1]); 1 -> String.format(Locale.US, "%.1f °C", t[0]); else -> "?" }
        }))
        i.ram?.let { add(Row("RAM", Readout.ram(it).removePrefix("RAM: "))) }
        add(Row("NETWORK CALLS", i.networkCalls.toString()))
        add(Row("ANSWERED BY", i.answeredBy))
        add(Row("TOKENS/S", i.tokensPerSecond?.let { String.format(Locale.US, "%.1f", it) + if (i.tokensEstimated) " (estimate)" else "" } ?: "not measured"))
    }
}
