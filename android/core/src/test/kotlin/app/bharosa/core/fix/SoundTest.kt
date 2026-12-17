package app.bharosa.core.fix

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SoundTest {
    private fun s(filter: Filter = Filter.ALL, ringer: Ringer = Ringer.NORMAL, vol: Int = 7, max: Int = 10, access: Boolean = true) =
        SoundState(filter, ringer, if (ringer == Ringer.NORMAL) vol else 0, max, access)

    /** Simulates what Android does with the changes, so fix -> verify can be checked end to end. */
    private fun apply(st: SoundState, changes: List<SoundChange>, restoredVolume: Int = 5): SoundState {
        var x = st
        for (c in changes) x = when (c) {
            is SoundChange.SetFilter -> x.copy(filter = c.to)
            is SoundChange.SetRinger -> x.copy(ringer = c.to, ringVolume = if (c.to == Ringer.NORMAL) restoredVolume else 0)
            is SoundChange.RaiseRingVolume -> if (x.ringVolume == 0) x.copy(ringVolume = c.to) else x
            is SoundChange.SetRingVolume -> x.copy(ringVolume = c.to)
        }
        return x
    }

    @Test fun noFaultWhenAllNormal() {
        val p = Sound.decide(s())
        assertFalse(p.fault)
        assertTrue(p.causes.isEmpty())
        assertTrue(p.changes.isEmpty())
        assertNull(p.blockedBy)
        assertTrue("Fault: none" in p.readout)
        assertTrue(p.say.en.startsWith("Sound for calls looks fine"))
    }

    @Test fun noFaultEvenWithoutPolicyAccess() {
        val p = Sound.decide(s(access = false))
        assertFalse(p.fault)
        assertNull(p.blockedBy)
    }

    @Test fun dndOnIsFirstCauseAndTurnsFilterToAll() {
        for (f in listOf(Filter.PRIORITY, Filter.ALARMS, Filter.NONE)) {
            val p = Sound.decide(s(filter = f))
            assertTrue(p.fault)
            assertEquals(listOf(SoundCause.DND_ON), p.causes)
            assertEquals(listOf<SoundChange>(SoundChange.SetFilter(Filter.ALL)), p.changes)
            assertTrue(p.say.en.startsWith("Do Not Disturb is on"))
        }
    }

    @Test fun unknownFilterIsNotDnd() {
        assertFalse(Sound.decide(s(filter = Filter.UNKNOWN)).fault)
    }

    @Test fun silentNeedsPolicyAndRaisesVolumeIfStillZero() {
        val p = Sound.decide(s(ringer = Ringer.SILENT))
        assertEquals(listOf(SoundCause.SILENT), p.causes)
        assertEquals(listOf(SoundChange.SetRinger(Ringer.NORMAL), SoundChange.RaiseRingVolume(7)), p.changes)
        assertNull(p.blockedBy)
        assertEquals(Permission.NOTIFICATION_POLICY, Sound.decide(s(ringer = Ringer.SILENT, access = false)).blockedBy)
    }

    @Test fun vibrateDoesNotNeedPolicy() {
        val p = Sound.decide(s(ringer = Ringer.VIBRATE, access = false))
        assertEquals(listOf(SoundCause.VIBRATE), p.causes)
        assertNull(p.blockedBy)
        assertTrue(p.say.en.contains("vibrate"))
    }

    @Test fun volumeZeroInNormalMode() {
        val p = Sound.decide(s(vol = 0, max = 15, access = false))
        assertEquals(listOf(SoundCause.RING_VOLUME_ZERO), p.causes)
        assertEquals(listOf<SoundChange>(SoundChange.RaiseRingVolume(10)), p.changes)
        assertNull(p.blockedBy)
    }

    @Test fun dndWithoutAccessIsBlocked() {
        val p = Sound.decide(s(filter = Filter.PRIORITY, access = false))
        assertTrue(p.fault)
        assertEquals(Permission.NOTIFICATION_POLICY, p.blockedBy)
        assertTrue(p.readout.any { it.contains("NOT granted") })
        assertTrue(p.readout.any { it.contains("blocked") })
    }

    @Test fun targetVolume() {
        assertEquals(0, Sound.target(0))
        assertEquals(1, Sound.target(1))
        assertEquals(4, Sound.target(7))
        assertEquals(10, Sound.target(15))
    }

    @Test fun everyCombinationFixesToPass() {
        for (f in Filter.entries) for (r in Ringer.entries) for (v in listOf(0, 3)) for (a in listOf(true, false)) {
            val before = s(f, r, v, 10, a)
            val p = Sound.decide(before)
            assertEquals(p.causes.isNotEmpty(), p.fault, "$before")
            assertEquals(4 + if (p.fault) 2 else 1, p.readout.size, "$before")
            p.say.all().forEach { assertTrue(it.isNotBlank(), "$before") }
            if (!p.fault) {
                assertEquals(Result.PASS, Sound.verify(before).result)
                continue
            }
            assertEquals(Result.FAIL, Sound.verify(before).result, "$before")
            // Blocked only when DND or silent and no access.
            val shouldBlock = !a && (f.dndOn || r == Ringer.SILENT)
            assertEquals(shouldBlock, p.blockedBy != null, "$before")
            if (shouldBlock) continue
            // Fix with the restored volume 0 too (some builds don't restore it).
            for (restored in listOf(0, 4)) {
                val after = apply(before, p.changes, restored)
                val v2 = Sound.verify(after)
                assertEquals(Result.PASS, v2.result, "$before -> $after")
                assertTrue(v2.readout.single().startsWith("Verify: PASS"))
                assertEquals(Sound.DONE, v2.say)
                // Undo goes back to exactly the state before (volume only when it was normal).
                val undone = apply(after, Sound.undo(before, after), restoredVolume = before.ringVolume)
                assertEquals(before.filter, undone.filter, "$before")
                assertEquals(before.ringer, undone.ringer, "$before")
                if (before.ringer == Ringer.NORMAL) assertEquals(before.ringVolume, undone.ringVolume, "$before")
            }
        }
    }

    @Test fun undoOrderIsVolumeRingerFilter() {
        val before = s(filter = Filter.PRIORITY, vol = 0)
        val after = s(vol = 7)
        assertEquals(listOf(SoundChange.SetRingVolume(0), SoundChange.SetFilter(Filter.PRIORITY)), Sound.undo(before, after))
        val b2 = s(filter = Filter.NONE, ringer = Ringer.SILENT)
        val u2 = Sound.undo(b2, s(vol = 7))
        assertEquals(listOf(SoundChange.SetRinger(Ringer.SILENT), SoundChange.SetFilter(Filter.NONE)), u2)
    }

    @Test fun undoWhenNothingChangedIsEmpty() {
        assertTrue(Sound.undo(s(), s()).isEmpty())
    }

    @Test fun verifyFailNamesWhatIsLeft() {
        val v = Sound.verify(s(filter = Filter.PRIORITY))
        assertEquals(Result.FAIL, v.result)
        assertTrue(v.readout.single().startsWith("Verify: FAIL"))
        assertTrue(v.readout.single().contains("DND_ON"))
        assertEquals(Common.NOT_FULLY, v.say)
    }
}
