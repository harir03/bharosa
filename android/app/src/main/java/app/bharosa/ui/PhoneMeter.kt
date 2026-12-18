package app.bharosa.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Debug
import android.os.PowerManager
import app.bharosa.core.flow.Readout
import app.bharosa.service

/**
 * Battery and heat, read through public APIs that need no permission.
 * Phone-only, untested: the values come from the phone's own sensors.
 */
class PhoneMeter(private val ctx: Context) {

    data class Reading(val thermal: Int?, val batteryPct: Int?, val tempC: Double?)

    fun read() = Reading(thermal(), batteryPct(), batteryTempC())

    /** Bharosa's own PSS (Debug.getMemoryInfo) and the phone's free and total RAM. */
    fun ram(): Readout.Ram = try {
        val mi = ActivityManager.MemoryInfo().also { ctx.service<ActivityManager>().getMemoryInfo(it) }
        val dm = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
        Readout.Ram(dm.totalPss.toLong(), mi.availMem, mi.totalMem)
    } catch (_: RuntimeException) { Readout.Ram(null, null, null) }

    /** PowerManager.THERMAL_STATUS_* (API 29+). */
    fun thermal(): Int? = try { ctx.service<PowerManager>().currentThermalStatus } catch (_: RuntimeException) { null }

    /** BATTERY_PROPERTY_CAPACITY; Integer.MIN_VALUE (or anything outside 0..100) means not supported. */
    fun batteryPct(): Int? = try {
        ctx.service<BatteryManager>().getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }
    } catch (_: RuntimeException) { null }

    /** Battery temperature from the sticky ACTION_BATTERY_CHANGED broadcast, in tenths of a degree. */
    fun batteryTempC(): Double? = try {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        if (t == Int.MIN_VALUE) null else t / 10.0
    } catch (_: RuntimeException) { null }
}
