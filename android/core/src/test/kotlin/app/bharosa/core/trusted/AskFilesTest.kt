package app.bharosa.core.trusted

import app.bharosa.core.access.Refusal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AskFilesTest {
    private val now = 1_766_200_000_000L

    @Test fun namesAreOursAndServedOnlyIfValid() {
        val n = AskFiles.name(AskFiles.Kind.RECORDING, now, "audio/ogg", 0x1234abcdL)
        assertEquals("rec_${now}_1234abcd.ogg", n)
        assertTrue(AskFiles.valid(n))
        assertEquals("audio/ogg", AskFiles.mimeOf(n))
        assertEquals("mp4", AskFiles.name(AskFiles.Kind.RECORDING, now, "video/quicktime", 1).substringAfterLast('.'))
        assertEquals("m4a", AskFiles.name(AskFiles.Kind.RECORDING, now, null, 1).substringAfterLast('.'))
        val shot = AskFiles.name(AskFiles.Kind.SCREENSHOT, now, null, -1)
        assertTrue(shot.startsWith("shot_") && shot.endsWith(".jpg") && AskFiles.valid(shot), shot)
        for (bad in listOf("../shared_prefs/trusted.xml", "rec_1_1234abcd.ogg/../x", "steps.jsonl", "rec_1_1234abcd.bin", "rec_1_zz34abcd.ogg",
            "shot_1_1234abcd.jpg.ogg", "", ".", "rec_1_1234abcd.OGG"))
            assertFalse(AskFiles.valid(bad), bad)
    }

    @Test fun filesAreDeletedAfterTheirTime() {
        val rec = AskFiles.name(AskFiles.Kind.RECORDING, now, "audio/mp4", 7)
        val shot = AskFiles.name(AskFiles.Kind.SCREENSHOT, now, null, 7)
        assertFalse(AskFiles.expired(rec, now, now + 29 * 60_000L))
        assertTrue(AskFiles.expired(rec, now, now + 30 * 60_000L))
        assertFalse(AskFiles.expired(shot, now, now + 14 * 60_000L))
        assertTrue(AskFiles.expired(shot, now, now + 15 * 60_000L))
        assertTrue(AskFiles.expired("something_else.txt", now, now), "anything else in the folder goes")
        assertTrue(AskFiles.expired(rec, now + 3_600_000L, now), "a time in the future (clock change) goes too")
    }

    @Test fun whichScreensMayAttachAPicture() {
        val chat = "Ravi Kumar\nHello aunty, did you see the photo of the new house? Call me when free\nToday"
        assertTrue(ScreenPicture.mayAttach(null, moneyApp = false, text = chat))
        // Never a screen the Guard refuses, a money app, or one whose words weren't read.
        for (r in Refusal.entries) assertFalse(ScreenPicture.mayAttach(r, false, chat), r.name)
        assertFalse(ScreenPicture.mayAttach(null, moneyApp = true, text = chat))
        assertFalse(ScreenPicture.mayAttach(null, false, null))
        assertFalse(ScreenPicture.mayAttach(null, false, "  "))
        // Never with a code or card, account or password words visible: words only, then.
        for (t in listOf("Your OTP is 482913. Do not share", "482913 is your login code", "Use 48 29 13 to continue", "Amazon: 4829",
            "Card number 4111 1111 1111 1111", "Account number ending 1234", "Enter your password", "UPI PIN", "Avl bal Rs 12,000"))
            assertFalse(ScreenPicture.mayAttach(null, false, "$chat\n$t"), t)
        // A year is not a code.
        assertTrue(ScreenPicture.mayAttach(null, false, "Happy new year 2027 to all of you!"))
    }

    @Test fun aKeptScreenshotGoesAfterFifteenMinutes() {
        val k = ScreenPicture.Kept(byteArrayOf(1, 2, 3), now)
        assertEquals(3, k.get(now + 60_000L)?.size)
        assertNull(k.get(now + 15 * 60_000L))
        assertNull(k.get(now + 60_000L), "once gone, it stays gone")
        val d = ScreenPicture.Kept(byteArrayOf(1), now)
        d.drop()
        assertNull(d.get(now))
    }
}
