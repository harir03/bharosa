package app.bharosa.core.flow

import app.bharosa.core.Step
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Text for the on-screen readout and its header, kept here so it is tested on the JVM. */
object Readout {
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.US)

    /** "18:04:05.120  PICKED  Picked: TORCH_ON …  (0.4 ms)" */
    fun line(step: Step, zone: ZoneId = ZoneId.systemDefault()): String {
        val time = clock.format(Instant.ofEpochMilli(step.atMillis).atZone(zone))
        val ms = step.ms?.let { "  (${millis(it)})" } ?: ""
        return "$time  ${step.stage.name.padEnd(7)}  ${step.text}$ms"
    }

    /** "0.4 ms", "312 ms", "2.41 s" */
    fun millis(ms: Double): String = when {
        ms < 10 -> String.format(Locale.US, "%.1f ms", ms)
        ms < 1000 -> String.format(Locale.US, "%.0f ms", ms)
        else -> String.format(Locale.US, "%.2f s", ms / 1000)
    }

    /**
     * The header line judges read on the mirrored screen. "Bharosa network
     * calls" is a constant 0 and says only what is true: Bharosa has no
     * INTERNET permission, so it cannot make one. It does not claim the
     * phone's own speech service stays offline; [VoiceClaims] says that per
     * request (review B4).
     */
    fun header(
        thermalStatus: Int?,
        batteryPct: Int?,
        batteryTempC: Double?,
        lastTotalMs: Double?,
        liveMs: Double?,
    ): String = buildString {
        append(VoiceClaims.NETWORK)
        append("  ·  Heat: ").append(thermalStatus?.let { Meter.thermalName(it) } ?: "?")
        batteryTempC?.let { append(String.format(Locale.US, " (%.1f °C)", it)) }
        append("  ·  Battery: ").append(batteryPct?.let { "$it%" } ?: "?")
        append("  ·  Last request: ").append(lastTotalMs?.let { millis(it) } ?: "—")
        if (liveMs != null) append("  ·  Now: ").append(millis(liveMs))
    }
}
