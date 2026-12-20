package app.bharosa.core.fix

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The six phone fixes added on 20 Dec: detect, cause spoken, plan, verify ("I checked"), undo. */
class NewFixesTest {

    private fun Tri.allSet() = en.isNotBlank() && hi.isNotBlank() && te.isNotBlank()

    // ---- Bluetooth --------------------------------------------------------

    @Test fun bluetoothOffIsTheCauseAndTheSwitchIsGuided() {
        val s = BtState(hasBluetooth = true, on = false, audioOut = null, paired = listOf("Boat Rockerz"))
        val p = Bluetooth.decide(s)
        assertTrue(p.fault); assertEquals(BtCause.OFF, p.cause)
        assertTrue(p.say.en.startsWith("Bluetooth is off"), p.say.en)
        assertTrue(p.say.en.endsWith("?")); assertTrue(p.say.allSet())
        assertEquals(true, Bluetooth.guideWant(s)!!.steps.single().wantChecked)
    }

    @Test fun bluetoothOnButNotConnectedNamesThePairedEarphones() {
        val s = BtState(true, true, null, listOf("Boat Rockerz", "JBL Tune"))
        val p = Bluetooth.decide(s)
        assertEquals(BtCause.NOT_CONNECTED, p.cause)
        assertTrue(p.say.en.contains("Boat Rockerz, JBL Tune"), p.say.en)
        assertEquals(listOf("Boat Rockerz", "JBL Tune"), Bluetooth.guideWant(s)!!.steps.single().labels)
        // Without BLUETOOTH_CONNECT the names are unknown: still a fault, no guide on a name.
        val blind = BtState(true, true, null, null)
        assertEquals(BtCause.NOT_CONNECTED, Bluetooth.cause(blind))
        assertNull(Bluetooth.guideWant(blind))
        assertTrue(Bluetooth.readout(blind).any { it.contains("optional") })
    }

    @Test fun bluetoothNothingPairedAndNothingWrong() {
        assertEquals(BtCause.NOT_PAIRED, Bluetooth.cause(BtState(true, true, null, emptyList())))
        val ok = Bluetooth.decide(BtState(true, true, "Boat Rockerz", listOf("Boat Rockerz")))
        assertFalse(ok.fault); assertTrue(ok.say.en.contains("connected"))
        assertFalse(Bluetooth.decide(BtState(false, false, null, null)).fault)
    }

    @Test fun bluetoothVerifySaysChecked() {
        val v = Bluetooth.verify(BtState(true, true, "Boat Rockerz", null))
        assertEquals(Result.PASS, v.result)
        assertTrue(v.say.en.startsWith("I checked"), v.say.en); assertTrue(v.readout.single().startsWith("Verify: PASS"))
        assertEquals(Result.FAIL, Bluetooth.verify(BtState(true, false, null, null)).result)
    }

    // ---- Wi-Fi --------------------------------------------------------------

    @Test fun wifiCausesInOrder() {
        assertEquals(WifiCause.OFF, Wifi.cause(WifiState(false, false, false, false)))
        assertEquals(WifiCause.NOT_CONNECTED, Wifi.cause(WifiState(true, false, false, false, onMobile = true)))
        assertEquals(WifiCause.NO_INTERNET, Wifi.cause(WifiState(true, true, false, false)))
        assertNull(Wifi.cause(WifiState(true, true, true, false)))
        val p = Wifi.decide(WifiState(false, false, false, false))
        assertTrue(p.fault); assertTrue(p.say.en.startsWith("Wi-Fi is off")); assertTrue(p.say.allSet())
        assertNotNull(Wifi.guideWant(WifiCause.OFF)); assertNull(Wifi.guideWant(WifiCause.NO_INTERNET))
        assertTrue(Wifi.decide(WifiState(true, true, false, false)).say.en.contains("router"))
    }

    @Test fun wifiVerify() {
        val v = Wifi.verify(WifiState(true, true, true, false))
        assertEquals(Result.PASS, v.result); assertTrue(v.say.en.startsWith("I checked"))
        assertEquals(Result.FAIL, Wifi.verify(WifiState(true, false, false, false)).result)
    }

    // ---- mic and camera -------------------------------------------------------

    @Test fun appWithoutThePermissionIsTheCause() {
        val s = SensorState(Sensor.MIC, "WhatsApp", appInstalled = true, appGranted = false, toggleExists = true)
        val p = Privacy.decide(s)
        assertEquals(SensorCause.APP_DENIED, p.cause)
        assertEquals("WhatsApp is not allowed to use the microphone. Shall I open its page so you can allow it?", p.say.en)
        val g = Privacy.guideWant(s)!!
        assertEquals(3, g.steps.size); assertEquals(listOf("WhatsApp"), g.mustShow); assertEquals(true, g.steps.last().wantChecked)
        assertTrue("com.google.android.permissioncontroller" in g.inPackages && "com.android.settings" in g.inPackages)
    }

    @Test fun grantedAppOrNoAppPointsAtAndroidsSwitchWhichCantBeRead() {
        val s = SensorState(Sensor.CAMERA, "WhatsApp", true, true, toggleExists = true)
        val p = Privacy.decide(s)
        assertEquals(SensorCause.SWITCH_MAY_BLOCK, p.cause)
        assertTrue(p.say.en.contains("can't read it"), p.say.en)
        assertTrue(p.readout.any { it.contains("can't be read") })
        assertEquals("Camera access", Privacy.guideWant(s)!!.steps.single().labels.first())
        // Android 11 and older: no switch; with no app named, ask which app.
        val old = Privacy.decide(SensorState(Sensor.MIC, null, false, null, toggleExists = false))
        assertFalse(old.fault); assertTrue(old.say.en.startsWith("Which app"))
        assertFalse(Privacy.decide(SensorState(Sensor.MIC, "Telegram", false, null, false)).fault)
    }

    @Test fun sensorVerify() {
        val after = SensorState(Sensor.MIC, "WhatsApp", true, true, true)
        val pass = Privacy.verify(SensorCause.APP_DENIED, after, null)
        assertEquals(Result.PASS, pass.result); assertTrue(pass.say.en.startsWith("I checked"))
        assertEquals(Result.FAIL, Privacy.verify(SensorCause.APP_DENIED, after.copy(appGranted = false), null).result)
        assertEquals(Result.PASS, Privacy.verify(SensorCause.SWITCH_MAY_BLOCK, after, guideSawOn = true).result)
        assertEquals(Result.CANNOT_READ, Privacy.verify(SensorCause.SWITCH_MAY_BLOCK, after, guideSawOn = null).result)
    }

    // ---- auto-rotate ---------------------------------------------------------

    @Test fun rotateOffIsTurnedOnAfterAYesAndPutBack() {
        val s = RotateState(auto = false, canWrite = true)
        val p = Rotate.decide(s, still = false)
        assertTrue(p.fault); assertEquals(true, p.to); assertNull(p.blockedBy)
        assertTrue(p.say.en.endsWith("Shall I turn auto-rotate on?"))
        assertEquals(Result.PASS, Rotate.verify(RotateState(true, true), still = false).result)
        assertTrue(Rotate.verify(RotateState(true, true), false).say.en.startsWith("I checked"))
        assertEquals(false, Rotate.undo(s, RotateState(true, true)))
        assertNull(Rotate.undo(s, s))
    }

    @Test fun rotateKeepsTurningWantsItOffAndNeedsWriteSettings() {
        val p = Rotate.decide(RotateState(auto = true, canWrite = false), still = true)
        assertEquals(false, p.to); assertEquals(Permission.WRITE_SETTINGS, p.blockedBy)
        assertFalse(Rotate.decide(RotateState(true, true), still = false).fault)
        assertFalse(Rotate.decide(RotateState(false, true), still = true).fault)
        assertTrue(Rotate.wantsStill(mapOf("want" to "still"))); assertFalse(Rotate.wantsStill(emptyMap()))
    }

    // ---- keyboard ----------------------------------------------------------------

    @Test fun keyboardSwitchWhenTheLanguageIsAddedElseAdd() {
        val added = KeyboardState("Gboard", "en-US", listOf("en-US", "te-IN"))
        val sw = Keyboard.decide(added, "te")
        assertEquals(KeyboardCause.SWITCH, sw.cause); assertTrue(sw.say.en.startsWith("Telugu is added"))
        assertNull(Keyboard.guideWant(KeyboardCause.SWITCH, "te"))
        val add = Keyboard.decide(KeyboardState("Gboard", "en_US", listOf("en_US")), "hi")
        assertEquals(KeyboardCause.ADD, add.cause)
        assertEquals(3, Keyboard.guideWant(KeyboardCause.ADD, "hi")!!.steps.size)
        assertFalse(Keyboard.decide(KeyboardState("Gboard", "te_IN", null), "te").fault)
        val none = Keyboard.decide(added, null)
        assertFalse(none.fault); assertTrue(none.say.en.contains("English"))
    }

    @Test fun keyboardVerify() {
        assertEquals(Result.PASS, Keyboard.verify("te", KeyboardState("Gboard", "te-IN", null)).result)
        assertEquals(Result.CANNOT_READ, Keyboard.verify("te", KeyboardState("Gboard", null, listOf("te"))).result)
        assertEquals(Result.FAIL, Keyboard.verify("te", KeyboardState("Gboard", "en", listOf("en"))).result)
        assertEquals("te", Keyboard.base("te_IN")); assertEquals("hi", Keyboard.want(mapOf("lang" to "hi-IN")))
        assertNull(Keyboard.want(mapOf("lang" to "fr")))
    }

    @Test fun everyNewLineIsInThreeLanguages() {
        val lines = listOf(Bluetooth.guide(BtCause.OFF), Bluetooth.guide(BtCause.NOT_CONNECTED), Bluetooth.guide(BtCause.NOT_PAIRED),
            Wifi.guide(WifiCause.OFF), Wifi.guide(WifiCause.NO_INTERNET), Keyboard.guide(KeyboardCause.ADD, "te"),
            Keyboard.guide(KeyboardCause.SWITCH, "hi"), Checked.line("a", "b", "c"))
        for (l in lines) assertTrue(l.allSet(), l.toString())
        assertTrue(Checked.line("x", "y", "z").hi.startsWith("मैंने जाँच लिया"))
    }
}
