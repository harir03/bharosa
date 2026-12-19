package app.bharosa.core.fix

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NetworkTest {
    private fun n(airplane: Boolean = false, saver: DataSaverStatus = DataSaverStatus.DISABLED, net: Boolean = true, ok: Boolean = true) =
        NetState(airplane, saver, net, ok)

    @Test fun onlineAndSaverOffIsNoFault() {
        val p = Network.decide(n())
        assertFalse(p.fault)
        assertNull(p.page)
        assertNull(p.guide)
        assertTrue("Fault: none" in p.readout)
        assertEquals(Result.PASS, Network.verify(n()).result)
    }

    @Test fun airplaneWithWifiIsNotAFault() {
        assertFalse(Network.decide(n(airplane = true)).fault)
    }

    @Test fun airplaneWithoutNetwork() {
        val p = Network.decide(n(airplane = true, net = false, ok = false))
        assertEquals(listOf(NetCause.AIRPLANE), p.causes)
        assertEquals(NetPage.AIRPLANE, p.page)
        assertTrue(p.say.en.startsWith("Airplane mode is on"))
    }

    @Test fun dataSaverOnEvenWhenBharosaIsExempt() {
        for (st in listOf(DataSaverStatus.ENABLED, DataSaverStatus.WHITELISTED)) {
            val p = Network.decide(n(saver = st))
            assertEquals(listOf(NetCause.DATA_SAVER), p.causes)
            assertEquals(NetPage.DATA_SAVER, p.page)
            assertEquals(Network.guide(NetPage.DATA_SAVER), p.guide)
        }
        assertTrue(Network.readout(n(saver = DataSaverStatus.WHITELISTED)).any { it.contains("Bharosa exempt") })
    }

    @Test fun noNetworkAndNoInternet() {
        assertEquals(listOf(NetCause.NO_NETWORK), Network.decide(n(net = false, ok = false)).causes)
        val p = Network.decide(n(ok = false))
        assertEquals(listOf(NetCause.NO_INTERNET), p.causes)
        assertEquals(NetPage.INTERNET, p.page)
    }

    @Test fun airplaneComesBeforeDataSaver() {
        val p = Network.decide(n(airplane = true, saver = DataSaverStatus.ENABLED, net = false, ok = false))
        assertEquals(listOf(NetCause.AIRPLANE, NetCause.DATA_SAVER), p.causes)
        assertEquals(NetPage.AIRPLANE, p.page)
        // After airplane mode is off, verify still fails on Data Saver and says so.
        val v = Network.verify(n(saver = DataSaverStatus.ENABLED))
        assertEquals(Result.FAIL, v.result)
        assertTrue(v.readout.single().contains("DATA_SAVER"))
        assertEquals(Network.say(NetCause.DATA_SAVER), v.say)
    }

    @Test fun everyCombination() {
        for (a in listOf(false, true)) for (sv in DataSaverStatus.entries) for (net in listOf(false, true)) for (ok in listOf(false, true)) {
            if (!net && ok) continue  // validated needs a network
            val s = n(a, sv, net, ok)
            val p = Network.decide(s)
            val expectFault = !net || !ok || sv != DataSaverStatus.DISABLED
            assertEquals(expectFault, p.fault, "$s")
            assertEquals(expectFault, p.page != null, "$s")
            assertEquals(expectFault, p.guide != null, "$s")
            assertEquals(if (expectFault) Result.FAIL else Result.PASS, Network.verify(s).result, "$s")
            p.say.all().forEach { assertTrue(it.isNotBlank()) }
            assertEquals(3 + if (expectFault) 2 else 1, p.readout.size, "$s")
            if (!net) assertEquals(if (a) NetCause.AIRPLANE else NetCause.NO_NETWORK, p.causes.first(), "$s")
        }
    }

    // ---- slow mobile network (S4 "wrong network mode") ----
    private fun cell(kbps: Int, saver: DataSaverStatus = DataSaverStatus.DISABLED, cellular: Boolean = true) =
        NetState(airplane = false, dataSaver = saver, hasNetwork = true, validated = true, cellular = cellular, downKbps = kbps)

    @Test fun slowMobileDataReadsAs2gOnly() {
        val p = Network.decide(cell(70))
        assertEquals(listOf(NetCause.SLOW_NETWORK), p.causes)
        assertEquals(NetPage.NETWORK_MODE, p.page)
        assertTrue(p.say.en.contains("2G only"))
        assertTrue(p.readout.any { it == "Mobile data speed (Android's estimate): 70 kbps" })
        assertEquals(Network.guide(NetPage.NETWORK_MODE), p.guide)
    }

    @Test fun fastOrUnknownOrWifiIsNotSlow() {
        assertFalse(Network.decide(cell(30_000)).fault)              // LTE estimate
        assertFalse(Network.decide(cell(Network.SLOW_KBPS)).fault)    // the line itself is not slow
        assertFalse(Network.decide(cell(0)).fault)                   // unknown: no guess
        assertFalse(Network.decide(cell(70, cellular = false)).fault) // a slow Wi-Fi is not a network-mode fault
        assertTrue(Network.readout(cell(0)).any { it.endsWith("unknown") })
        assertTrue(Network.readout(cell(70, cellular = false)).none { it.startsWith("Mobile data speed") })
    }

    @Test fun dataSaverComesBeforeSlowAndVerifyNamesWhatIsLeft() {
        val p = Network.decide(cell(70, saver = DataSaverStatus.ENABLED))
        assertEquals(listOf(NetCause.DATA_SAVER, NetCause.SLOW_NETWORK), p.causes)
        assertEquals(NetPage.DATA_SAVER, p.page)
        val left = Network.verify(cell(70))
        assertEquals(Result.FAIL, left.result)
        assertTrue(left.say.en.contains("2G only"))
        assertEquals(Result.PASS, Network.verify(cell(30_000)).result)
    }

    @Test fun networkModeGuideHasTheRowThenTheRecommendedOption() {
        val w = Network.guideWant(NetPage.NETWORK_MODE)!!
        assertEquals(2, w.steps.size)
        assertNull(w.steps[0].wantChecked)
        assertEquals(true, w.steps[1].wantChecked)
        // "4G (recommended)" must not also match a plain "4G" row, or the ring would be ambiguous.
        assertTrue(app.bharosa.core.access.Finder.labelMatches("4G (recommended)", w.steps[1].labels))
        assertFalse(app.bharosa.core.access.Finder.labelMatches("4G", w.steps[1].labels))
        assertFalse(app.bharosa.core.access.Finder.labelMatches("2G", w.steps[1].labels))
    }
}
