package app.bharosa.core.entry

import app.bharosa.core.entry.HeadsetKeys.Act
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HeadsetKeysTest {
    @Test fun onePressStartsASecondStops() {
        assertEquals(Act.START, HeadsetKeys.act(HeadsetKeys.HEADSETHOOK, true, 0, listening = false, 1000, null))
        assertEquals(Act.STOP, HeadsetKeys.act(HeadsetKeys.MEDIA_PLAY_PAUSE, true, 0, listening = true, 3000, 1000))
    }

    @Test fun keyUpRepeatsAndOtherKeysDoNothing() {
        assertEquals(Act.NONE, HeadsetKeys.act(HeadsetKeys.HEADSETHOOK, false, 0, false, 1000, null))
        assertEquals(Act.NONE, HeadsetKeys.act(HeadsetKeys.HEADSETHOOK, true, 1, false, 1000, null))
        assertEquals(Act.NONE, HeadsetKeys.act(24 /* volume up */, true, 0, false, 1000, null))
    }

    @Test fun theSamePressTwiceCountsOnce() {
        assertEquals(Act.NONE, HeadsetKeys.act(HeadsetKeys.HEADSETHOOK, true, 0, listening = true, 1200, 1000))
        assertEquals(Act.STOP, HeadsetKeys.act(HeadsetKeys.HEADSETHOOK, true, 0, listening = true, 1000 + HeadsetKeys.DEBOUNCE_MS, 1000))
    }

    @Test fun pauseOnlyStopsAndPlayOnlyStarts() {
        assertEquals(Act.NONE, HeadsetKeys.act(HeadsetKeys.MEDIA_PAUSE, true, 0, listening = false, 5000, null))
        assertEquals(Act.STOP, HeadsetKeys.act(HeadsetKeys.MEDIA_STOP, true, 0, listening = true, 5000, null))
        assertEquals(Act.NONE, HeadsetKeys.act(HeadsetKeys.MEDIA_PLAY, true, 0, listening = true, 5000, null))
        assertEquals(Act.START, HeadsetKeys.act(HeadsetKeys.MEDIA_PLAY, true, 0, listening = false, 5000, null))
    }
}

class HeadsetRouteTest {
    private val sco = HeadsetRoute.Device(11, HeadsetRoute.TYPE_BLUETOOTH_SCO, "AA:BB:CC:DD:EE:FF")
    private val ble = HeadsetRoute.Device(12, HeadsetRoute.TYPE_BLE_HEADSET, "11:22:33:44:55:66")
    private val builtIn = HeadsetRoute.Device(1, 15, "")
    private val earpiece = HeadsetRoute.Device(2, 1, "")

    @Test fun picksTheOnlyHeadset() {
        assertEquals(11, HeadsetRoute().choose(listOf(builtIn, earpiece, sco), null))
        assertNull(HeadsetRoute().choose(listOf(builtIn, earpiece), null), "no headset: the phone's own mic")
    }

    @Test fun twoHeadsetsNeedAnAddressOrTheActiveOne() {
        assertNull(HeadsetRoute().choose(listOf(sco, ble), null))
        assertEquals(12, HeadsetRoute().choose(listOf(sco, ble), 12))
        assertEquals(11, HeadsetRoute("aa:bb:cc:dd:ee:ff").choose(listOf(sco, ble), null))
    }

    @Test fun maskedAddressesMatch() {
        val masked = sco.copy(address = "XX:XX:XX:XX:EE:FF")
        assertEquals(11, HeadsetRoute("AA:BB:CC:DD:EE:FF").choose(listOf(masked, ble), null))
    }

    @Test fun profileLimitsTheType() {
        assertEquals(12, HeadsetRoute(profile = HeadsetRoute.PROFILE_LE_AUDIO).choose(listOf(sco, ble), null))
        assertEquals(11, HeadsetRoute(profile = HeadsetRoute.PROFILE_HEADSET).choose(listOf(sco, ble), null))
    }
}
