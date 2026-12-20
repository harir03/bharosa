package app.bharosa.core.trusted

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrustedReplyTest {
    private companion object { const val WA = "com.whatsapp" }
    private val r = AskRecord("Ravi Kumar", "SON", "+919876543210", "com.whatsapp", 1_000_000L, via = WA)

    @Test fun the_asked_person_within_half_an_hour() {
        assertTrue(TrustedReply.fromAsked("Ravi Kumar", WA, r, 1_000_000L + 60_000))
        assertTrue(TrustedReply.fromAsked("Ravi Kumar, Family", WA, r, 1_000_000L + 60_000))       // a group: the sender is before the comma
        assertTrue(TrustedReply.fromAsked("+91 98765 43210", WA, r, 1_000_000L + 60_000))     // only the number shows
        assertFalse(TrustedReply.fromAsked("Ravi Kumar", WA, r, 1_000_000L + TrustedReply.WINDOW_MS + 1))
        assertFalse(TrustedReply.fromAsked("Ravi Kumar", WA, r, 999_000L))
        assertFalse(TrustedReply.fromAsked("Suresh", WA, r, 1_000_000L + 60_000))
        assertFalse(TrustedReply.fromAsked("Family, Ravi Kumar", WA, r, 1_000_000L + 60_000))
        assertFalse(TrustedReply.fromAsked("+91 90000 00000", WA, r, 1_000_000L + 60_000))
        assertFalse(TrustedReply.fromAsked(null, WA, r, 1_000_000L + 60_000))
        // A contact saved as just "Beta" is matched by that whole name, but not by another Beta-something.
        assertTrue(TrustedReply.fromAsked("Beta", WA, r.copy(name = "Beta"), 1_000_000L + 60_000))
        assertFalse(TrustedReply.fromAsked("Beta Sharma", WA, r.copy(name = "Beta"), 1_000_000L + 60_000))
    }

    /** Review 20 Dec: another sender, another app or a copied name must not pass as the trusted person. */
    @Test fun another_sender_or_app_is_not_the_answer() {
        val t = 1_000_000L + 60_000
        // One word of the name: another Ravi, or a "Kumar" someone.
        assertFalse(TrustedReply.fromAsked("Ravi", WA, r, t))
        assertFalse(TrustedReply.fromAsked("Kumar Sir", WA, r, t))
        assertFalse(TrustedReply.fromAsked("Ravi Kumar Bank Helpdesk", WA, r, t))
        // Word order of the contact's name does not matter; case and spacing neither.
        assertTrue(TrustedReply.fromAsked("kumar  RAVI", WA, r, t))
        // A WhatsApp profile name of someone not in contacts.
        assertFalse(TrustedReply.fromAsked("~Ravi Kumar", WA, r, t))
        assertFalse(TrustedReply.fromAsked("+91 90000 00000 ~Ravi Kumar", WA, r, t))
        // The name posted by any other app (an app that copies it, Instagram, Telegram, the SMS app when WhatsApp was opened).
        assertFalse(TrustedReply.fromAsked("Ravi Kumar", "com.evil.copycat", r, t))
        assertFalse(TrustedReply.fromAsked("Ravi Kumar", "org.telegram.messenger", r, t))
        assertFalse(TrustedReply.fromAsked("Ravi Kumar", "com.google.android.apps.messaging", r, t))
        assertFalse(TrustedReply.fromAsked("Ravi Kumar", null, r, t))
        // An ask saved before the messaging app was recorded: nothing counts.
        assertFalse(TrustedReply.fromAsked("Ravi Kumar", WA, r.copy(via = ""), t))
        // SMS asks: only the SMS app that was opened.
        val sms = r.copy(via = "com.google.android.apps.messaging")
        assertTrue(TrustedReply.fromAsked("+919876543210", "com.google.android.apps.messaging", sms, t))
        assertFalse(TrustedReply.fromAsked("+919876543210", WA, sms, t))
        // A number shown that is not theirs, even with their name beside it.
        assertFalse(TrustedReply.fromAsked("Ravi Kumar +91 90000 00000", WA, r, t))
        // A saved person with no usable number is never matched by a number.
        assertFalse(TrustedReply.fromAsked("+91 98765 43210", WA, r.copy(digits = ""), t))
    }

    @Test fun what_the_reply_says() {
        assertEquals(TrustedReply.Says.SCAM, TrustedReply.says("It's a scam, Papa. Don't reply, block the number. I'll call you."))
        assertEquals(TrustedReply.Says.SCAM, TrustedReply.says("Fake hai, mat bhejo"))
        assertEquals(TrustedReply.Says.SCAM, TrustedReply.says("यह धोखा है"))
        assertEquals(TrustedReply.Says.SCAM, TrustedReply.says("ఇది మోసం నాన్నా"))
        assertEquals(TrustedReply.Says.SCAM, TrustedReply.says("Not safe, don't click"))
        assertEquals(TrustedReply.Says.SCAM, TrustedReply.says("Those are scammers"))
        assertEquals(TrustedReply.Says.SAFE, TrustedReply.says("It's not a scam, it's from the bank"))
        assertEquals(TrustedReply.Says.SAFE, TrustedReply.says("Safe hai, pay kar do"))
        assertEquals(TrustedReply.Says.SAFE, TrustedReply.says("यह सही है"))
        assertNull(TrustedReply.says("Let me check and call you"))
        assertNull(TrustedReply.says(null))
    }

    @Test fun the_record_round_trips_and_bad_text_is_null() {
        assertEquals(r, TrustedReply.decode(TrustedReply.encode(r)))
        assertNull(TrustedReply.decode("{"))
        assertNull(TrustedReply.decode(null))
        assertNull(TrustedReply.decode("{\"name\":\"\",\"at\":1}"))
        // An older record (no "via") decodes with no messaging app, so no reply can match it.
        assertEquals("", TrustedReply.decode("{\"name\":\"Ravi\",\"at\":1}")?.via)
    }
}
