package app.bharosa.core.fix

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StorageTest {
    private val GB = 1_000_000_000L
    private fun st(free: Long, total: Long = 64 * GB, readable: Boolean = true, old: Int = 240, oldBytes: Long = 9 * GB, trash: Boolean = true) =
        StorageState(free, total, readable, old, oldBytes, trash)

    @Test fun lowIsUnderTenPercentOrUnderTwoGb() {
        assertTrue(Storage.low(st(1 * GB)))
        assertTrue(Storage.low(st(5 * GB)))            // 7.8% of 64
        assertFalse(Storage.low(st(10 * GB)))
        assertTrue(Storage.low(st(1_900_000_000L, total = 16 * GB)))
        assertFalse(Storage.low(st(0, total = 0)), "unknown total is not low")
    }

    @Test fun gbHasOneDecimal() {
        assertEquals("3.4 GB", Storage.gb(3_420_000_000L))
        assertEquals("0.2 GB", Storage.gb(160_000_000L))
        assertEquals("0.0 GB", Storage.gb(-5))
    }

    @Test fun spaceFineMeansNoFaultAndNoAction() {
        val p = Storage.decide(st(20 * GB))
        assertFalse(p.fault); assertNull(p.action)
        assertTrue(p.say.en.contains("20.0 GB free"))
    }

    @Test fun oldVideosGoToTheBinAfterAYesThatSaysHowMany() {
        val p = Storage.decide(st(1 * GB))
        assertEquals(StorageAction.TRASH_OLD_VIDEOS, p.action)
        assertNull(p.blockedBy)
        assertTrue(p.say.en.contains("240 videos older than a year, 9.0 GB"), p.say.en)
        assertTrue(p.say.en.contains("bin") && p.say.en.contains("30 days"), "says it can be put back")
        assertFalse(p.say.en.contains("delete", ignoreCase = true), "never says delete")
    }

    @Test fun noVideoPermissionAsksForIt() {
        val p = Storage.decide(st(1 * GB, readable = false))
        assertEquals(Permission.VIDEOS, p.blockedBy)
    }

    @Test fun androidTenOrNoOldVideosOpensTheStoragePage() {
        assertEquals(StorageAction.OPEN_STORAGE_PAGE, Storage.decide(st(1 * GB, trash = false)).action)
        assertEquals(StorageAction.OPEN_STORAGE_PAGE, Storage.decide(st(1 * GB, old = 0, oldBytes = 0)).action)
        assertNull(Storage.decide(st(1 * GB, readable = false, trash = false)).blockedBy, "no permission needed for the page")
    }

    @Test fun verifyPassesOnlyWhenVideosMoved() {
        val before = st(1 * GB)
        val moved = Storage.verify(StorageAction.TRASH_OLD_VIDEOS, before, st(10 * GB, old = 0, oldBytes = 0))
        assertEquals(Result.PASS, moved.result)
        assertTrue(moved.say.en.startsWith("Done. 240 videos are in the bin"))
        val denied = Storage.verify(StorageAction.TRASH_OLD_VIDEOS, before, before)
        assertEquals(Result.FAIL, denied.result)
        assertTrue(denied.say.en.contains("still there"))
    }

    @Test fun pageVerifyCannotReadWhileStillLow() {
        assertEquals(Result.CANNOT_READ, Storage.verify(StorageAction.OPEN_STORAGE_PAGE, st(1 * GB), st(1 * GB)).result)
        assertEquals(Result.PASS, Storage.verify(StorageAction.OPEN_STORAGE_PAGE, st(1 * GB), st(12 * GB)).result)
    }

    @Test fun matcherHearsPhoneFull() {
        for (t in listOf("my phone is full", "no space on my phone", "फ़ोन भर गया है", "phone ki memory full ho gayi", "నా ఫోన్ నిండిపోయింది", "phone lo space ledu"))
            assertEquals(RecipeId.PHONE_FULL, Matcher.read(t).matches.singleOrNull()?.recipe, t)
    }

    @Test fun phoneFullNeedsAYes() = assertTrue(Risk.needsYes(RecipeId.PHONE_FULL))
}
