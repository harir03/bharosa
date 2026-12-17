package app.bharosa.core.fix

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppNotifTest {
    private fun a(installed: Boolean = true, filter: Filter = Filter.ALL, battOk: Boolean = true, access: Boolean = true) =
        AppNotifState("com.whatsapp", "WhatsApp", installed, filter, battOk, access)

    @Test fun packageSlotIsReadDefensively() {
        assertEquals("com.whatsapp", AppNotif.packageFrom(emptyMap()))
        assertEquals("org.telegram.messenger", AppNotif.packageFrom(mapOf("package" to " org.telegram.messenger ")))
        assertEquals("com.whatsapp", AppNotif.packageFrom(mapOf("package" to "")))
        assertEquals("com.whatsapp", AppNotif.packageFrom(mapOf("package" to "whatsapp")))
        assertEquals("com.whatsapp", AppNotif.packageFrom(mapOf("package" to "com.x; rm -rf")))
        assertEquals("com.whatsapp", AppNotif.packageFrom(mapOf("package" to "1com.bad")))
    }

    @Test fun notInstalledIsNoFault() {
        val p = AppNotif.decide(a(installed = false))
        assertFalse(p.fault)
        assertNull(p.action)
        assertEquals(listOf(AppNotifCause.NOT_INSTALLED), p.causes)
        assertTrue(p.say.en.contains("not on this phone"))
        assertTrue(p.readout.first().contains("not installed"))
    }

    @Test fun dndOnTurnsItOffDirectly() {
        val p = AppNotif.decide(a(filter = Filter.PRIORITY))
        assertTrue(p.fault)
        assertEquals(AppNotifAction.TurnOffDnd, p.action)
        assertNull(p.blockedBy)
        assertNull(p.guide)
        assertEquals(AppNotifCause.DND_ON, p.causes.first())
    }

    @Test fun dndWithoutAccessIsBlocked() {
        assertEquals(Permission.NOTIFICATION_POLICY, AppNotif.decide(a(filter = Filter.NONE, access = false)).blockedBy)
    }

    @Test fun dndOffOpensTheAppPageAndSaysWhichSwitch() {
        val p = AppNotif.decide(a(access = false))
        assertTrue(p.fault)  // always offered: the switch cannot be read
        assertEquals(AppNotifAction.OpenAppNotificationPage("com.whatsapp"), p.action)
        assertNull(p.blockedBy)  // opening a page needs no permission
        assertEquals(AppNotif.GUIDE, p.guide)
        assertTrue(p.guide!!.en.contains("Show notifications"))
        assertTrue(p.readout.any { it.contains("no public API reads it") })
        assertTrue(p.say.en.contains("WhatsApp"))
    }

    @Test fun batteryOptimisationIsAHint() {
        val p = AppNotif.decide(a(battOk = false))
        assertTrue(AppNotifCause.BATTERY_OPTIMISED in p.causes)
        assertTrue(p.readout.any { it.startsWith("Next if still missing") })
        assertFalse(AppNotif.decide(a()).readout.any { it.startsWith("Next if still missing") })
    }

    @Test fun verifyDndPathPassOrFail() {
        assertEquals(Result.PASS, AppNotif.verify(AppNotifAction.TurnOffDnd, a()).result)
        val v = AppNotif.verify(AppNotifAction.TurnOffDnd, a(filter = Filter.PRIORITY))
        assertEquals(Result.FAIL, v.result)
        assertTrue(v.readout.single().startsWith("Verify: FAIL"))
    }

    @Test fun verifyPagePathCannotRead() {
        val v = AppNotif.verify(AppNotifAction.OpenAppNotificationPage("com.whatsapp"), a())
        assertEquals(Result.CANNOT_READ, v.result)
        assertTrue(v.readout.single().startsWith("Verify: CANNOT READ"))
    }

    @Test fun everyCombination() {
        for (i in listOf(true, false)) for (f in Filter.entries) for (b in listOf(true, false)) for (acc in listOf(true, false)) {
            val s = a(i, f, b, acc)
            val p = AppNotif.decide(s)
            assertEquals(i, p.fault, "$s")
            p.say.all().forEach { assertTrue(it.isNotBlank(), "$s") }
            if (!i) continue
            assertEquals(if (f.dndOn) AppNotifAction.TurnOffDnd else AppNotifAction.OpenAppNotificationPage("com.whatsapp"), p.action, "$s")
            assertEquals(f.dndOn && !acc, p.blockedBy != null, "$s")
            assertTrue(AppNotifCause.SWITCH_UNREADABLE in p.causes, "$s")
        }
    }
}
