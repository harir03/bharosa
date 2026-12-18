package app.bharosa.core.flow

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RamReadoutTest {
    @Test fun ramLine() {
        assertEquals("RAM: Bharosa 85 MB, phone 3.1 of 8.0 GB free",
            Readout.ram(Readout.Ram(85 * 1024L, 3_100_000_000L, 8_000_000_000L)))
        assertEquals("RAM: Bharosa ?, phone ?", Readout.ram(Readout.Ram(null, null, null)))
        assertEquals("RAM: Bharosa ?, phone ?", Readout.ram(Readout.Ram(0, 5L, 0L)))
    }

    @Test fun headerAddsRamOnlyWhenRead() {
        val plain = Readout.header(null, null, null, null, null)
        assertEquals(plain, Readout.header(null, null, null, null, null, null))
        val h = Readout.header(1, 80, null, null, null, Readout.Ram(100 * 1024L, 2_000_000_000L, 6_000_000_000L))
        assertTrue(h.endsWith("  ·  RAM: Bharosa 100 MB, phone 2.0 of 6.0 GB free"), h)
    }
}
