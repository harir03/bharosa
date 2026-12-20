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
     * calls" is [netCalls], the cloud AI's requests since the app started
     * ([NetCalls]; the cloud AI is Bharosa's only network use since 20 Dec),
     * with whether the cloud AI is on now ([VoiceClaims.network]). It is 0 only
     * while nothing was sent. It does not claim the phone's own speech service
     * stays offline; [VoiceClaims] says that per request (review B4).
     */
    fun header(
        thermalStatus: Int?,
        batteryPct: Int?,
        batteryTempC: Double?,
        lastTotalMs: Double?,
        liveMs: Double?,
        ram: Ram? = null,
        /** The model's last reply speed, when a model answered (TokenRate.label: "18.4 tok/s (estimate)"). */
        rate: app.bharosa.core.model.TokenRate? = null,
        /** Bharosa's network calls since the app started ([NetCalls.total]). */
        netCalls: Int = 0,
        /** The cloud AI is on now. */
        cloudOn: Boolean = false,
    ): String = buildString {
        append(VoiceClaims.network(netCalls, cloudOn))
        append("  ·  Heat: ").append(thermalStatus?.let { Meter.thermalName(it) } ?: "?")
        batteryTempC?.let { append(String.format(Locale.US, " (%.1f °C)", it)) }
        append("  ·  Battery: ").append(batteryPct?.let { "$it%" } ?: "?")
        append("  ·  Last request: ").append(lastTotalMs?.let { millis(it) } ?: "—")
        if (liveMs != null) append("  ·  Now: ").append(millis(liveMs))
        ram?.let { append("  ·  ").append(ram(it)) }
        rate?.label()?.let { append("  ·  Model: ").append(it) }
    }

    /**
     * Memory for the header: Bharosa's own PSS (Debug.getMemoryInfo) and the
     * phone's free and total RAM (ActivityManager.MemoryInfo), in decimal GB.
     */
    data class Ram(val appPssKb: Long?, val phoneAvailBytes: Long?, val phoneTotalBytes: Long?)

    /** "RAM: Bharosa 85 MB, phone 3.1 of 8.0 GB free"; parts the phone did not report read "?". */
    fun ram(r: Ram): String {
        fun gb(b: Long) = String.format(Locale.US, "%.1f", b / 1e9)
        val app = r.appPssKb?.takeIf { it > 0 }?.let { "${(it + 512) / 1024} MB" } ?: "?"
        val phone = if (r.phoneAvailBytes != null && r.phoneTotalBytes != null && r.phoneTotalBytes > 0)
            "${gb(r.phoneAvailBytes)} of ${gb(r.phoneTotalBytes)} GB free" else "?"
        return "RAM: Bharosa $app, phone $phone"
    }
}
