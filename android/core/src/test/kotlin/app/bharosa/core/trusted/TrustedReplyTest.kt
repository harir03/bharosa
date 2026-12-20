package app.bharosa.core.trusted

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrustedReplyTest {
    private val r = AskRecord("Ravi Kumar", "SON", "+919876543210", "com.whatsapp", 1_000_000L)

    @Test fun the_asked_person_within_half_an_hour() {
        assertTrue(TrustedReply.fromAsked("Ravi Kumar", r, 1_000_000L + 60_000))
        assertTrue(TrustedReply.fromAsked("Ravi", r, 1_000_000L + 60_000))
        assertTrue(TrustedReply.fromAsked("Ravi, Family", r, 1_000_000L + 60_000))       // a group: the sender is before the comma
        assertTrue(TrustedReply.fromAsked("+91 98765 43210", r, 1_000_000L + 60_000))     // only the number shows
        assertFalse(TrustedReply.fromAsked("Ravi", r, 1_000_000L + TrustedReply.WINDOW_MS + 1))
        assertFalse(TrustedReply.fromAsked("Ravi", r, 999_000L))
        assertFalse(TrustedReply.fromAsked("Suresh", r, 1_000_000L + 60_000))
        assertFalse(TrustedReply.fromAsked("Family, Ravi", r, 1_000_000L + 60_000))
        assertFalse(TrustedReply.fromAsked("+91 90000 00000", r, 1_000_000L + 60_000))
        assertFalse(TrustedReply.fromAsked(null, r, 1_000_000L + 60_000))
        // A relation word in the saved name is not enough on its own (test swarm: unless it is the whole saved name, see TrustedReplyEdgeTest).
        assertFalse(TrustedReply.fromAsked("Beta", r.copy(name = "Ravi Beta"), 1_000_000L + 60_000))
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
    }
}
