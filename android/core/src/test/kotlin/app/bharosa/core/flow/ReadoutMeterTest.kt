package app.bharosa.core.flow

import app.bharosa.core.Stage
import app.bharosa.core.Step
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadoutMeterTest {

    @Test fun readoutLineShowsTimeStageTextAndDuration() {
        val s = Step(1_700_000_000_123L, Stage.PICKED, "Picked: TORCH_ON", ms = 0.42)
        assertEquals("22:13:20.123  PICKED   Picked: TORCH_ON  (0.4 ms)", Readout.line(s, ZoneOffset.UTC))
        assertEquals("22:13:20.123  SPEAK    Hi", Readout.line(Step(1_700_000_000_123L, Stage.SPEAK, "Hi"), ZoneOffset.UTC))
    }

    @Test fun millisPicksAReadableUnit() {
        assertEquals("0.4 ms", Readout.millis(0.42))
        assertEquals("312 ms", Readout.millis(312.2))
        assertEquals("2.41 s", Readout.millis(2414.0))
    }

    @Test fun headerSaysBharosasRealNetworkCalls() {
        assertEquals(
            "Bharosa network calls: 0  ·  Heat: light (36.5 °C)  ·  Battery: 87%  ·  Last request: 2.41 s  ·  Now: 0.4 ms",
            Readout.header(1, 87, 36.5, 2414.0, 0.42),
        )
        assertEquals("Bharosa network calls: 0  ·  Heat: ?  ·  Battery: ?  ·  Last request: —", Readout.header(null, null, null, null, null))
        // S6-1: with the cloud AI on, the header counts its requests instead of a constant 0.
        assertEquals(
            "Bharosa network calls: 3 (cloud AI on)  ·  Heat: light (36.5 °C)  ·  Battery: 87%  ·  Last request: 2.41 s",
            Readout.header(1, 87, 36.5, 2414.0, null, netCalls = 3, cloudOn = true),
        )
        assertEquals("Bharosa network calls: 0 (cloud AI on)  ·  Heat: ?  ·  Battery: ?  ·  Last request: —",
            Readout.header(null, null, null, null, null, netCalls = 0, cloudOn = true))
        assertEquals("Bharosa network calls: 3 (cloud AI now off)  ·  Heat: ?  ·  Battery: ?  ·  Last request: —",
            Readout.header(null, null, null, null, null, netCalls = 3, cloudOn = false))
    }

    @Test fun thermalNamesFollowPowerManager() {
        assertEquals(listOf("normal", "light", "moderate", "SEVERE", "CRITICAL", "EMERGENCY", "SHUTDOWN", "unknown (9)"),
            listOf(0, 1, 2, 3, 4, 5, 6, 9).map { Meter.thermalName(it) })
    }

    private fun sample(n: Int, b0: Int?, b1: Int?, h0: Int?, h1: Int?, c0: Double?, c1: Double?, ms: Double = 1000.0) =
        MeterSample(1000L + n, n, "TORCH_ON", "DONE", ms, b0, b1, h0, h1, c0, c1)

    @Test fun meterTotalsATwentyTaskRun() {
        val m = Meter()
        assertNull(m.batteryUsed())
        assertEquals("Run: 0 requests  ·  battery used ?  ·  peak heat ?", m.summary())
        for (i in 1..20) m.add(sample(i, 90 - (i - 1) / 10, 90 - i / 10, if (i > 15) 1 else 0, if (i > 14) 1 else 0, 34.0 + i * 0.1, 34.05 + i * 0.1, ms = 1200.0))
        assertEquals(20, m.count)
        assertEquals(2, m.batteryUsed())
        assertEquals(1, m.peakThermal())
        assertEquals(36.05, m.peakTempC()!!, 1e-9)
        assertEquals("Run: 20 requests  ·  battery used 2%  ·  peak heat light (36.1 °C)  ·  average 1.20 s", m.summary())
        m.reset()
        assertEquals(0, m.count)
    }

    @Test fun meterSampleJsonLine() {
        assertEquals(
            "{\"t\":1003,\"meter\":true,\"request\":3,\"recipe\":\"TORCH_ON\",\"ending\":\"DONE\",\"totalMs\":1000.0," +
                "\"batteryStart\":88,\"batteryEnd\":87,\"thermalStart\":0,\"thermalEnd\":null,\"tempCStart\":34.5,\"tempCEnd\":null,\"cloudCalls\":0}",
            sample(3, 88, 87, 0, null, 34.5, null).toJsonLine(),
        )
        assertEquals("\"recipe\":null", MeterSample(1, 1, null, "NO_MATCH", 1.0, null, null, null, null, null, null)
            .toJsonLine().let { Regex("\"recipe\":null").find(it)!!.value })
    }

    @Test fun meterLineCarriesTheRequestsNetworkCalls() {
        val line = MeterSample(1, 1, "TORCH_ON", "DONE", 1.0, null, null, null, null, null, null, cloudCalls = 2).toJsonLine()
        assertTrue(line.endsWith(",\"cloudCalls\":2}"), line)
        assertTrue(sample(1, null, null, null, null, null, null).toJsonLine().endsWith(",\"cloudCalls\":0}"))
    }
}
