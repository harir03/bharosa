package app.bharosa.core.trusted

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The trusted person's reply pushed to its edges (test swarm, 20 Dec). */
class TrustedReplyEdgeTest {
    private val at = 1_000_000L
    private val soon = at + 60_000
    private val ravi = AskRecord("Ravi Kumar", "SON", "+919876543210", "com.whatsapp", at, via = "com.whatsapp")

    @Test fun a_doubtful_or_negated_safe_is_never_a_green_safe() {
        // A green "Ravi says: safe" over a scam is the worst mistake this card can make.
        for (s in listOf("Not genuine, don't pay", "It's not fine", "This isn't genuine", "not ok at all",
                "I'm not sure it's safe", "Is it safe?", "safe?", "Don't know if it's genuine", "Maybe safe, let me check",
                "पता नहीं सही है या नहीं", "ఇది సురక్షితమో తెలియదు", "pata nahi safe hai ya nahi"))
            assertNotEquals(TrustedReply.Says.SAFE, TrustedReply.says(s), s)
        assertEquals(TrustedReply.Says.SCAM, TrustedReply.says("Not genuine, don't pay"))
        assertEquals(TrustedReply.Says.SCAM, TrustedReply.says("This isn't genuine"))
        // Plain answers still read as before.
        assertEquals(TrustedReply.Says.SAFE, TrustedReply.says("It's genuine, go ahead"))
        assertEquals(TrustedReply.Says.SAFE, TrustedReply.says("Safe hai"))
        assertEquals(TrustedReply.Says.SAFE, TrustedReply.says("Not a scam. It's fine."))
        assertEquals(TrustedReply.Says.SCAM, TrustedReply.says("Is this a scam? Yes it is a scam"))
    }

    @Test fun empty_and_odd_replies_say_nothing() {
        assertNull(TrustedReply.says(""))
        assertNull(TrustedReply.says("   "))
        assertNull(TrustedReply.says("👍"))
        assertNull(TrustedReply.says("ok"))
        assertNull(TrustedReply.says("x".repeat(5000)))
    }

    @Test fun someone_else_with_the_same_first_name_is_not_the_asked_person() {
        // A shop or another contact that only shares a word of the name.
        assertFalse(TrustedReply.fromAsked("Ravi Electricals", "com.whatsapp", ravi, soon))
        assertFalse(TrustedReply.fromAsked("Kumar Medicals", "com.whatsapp", ravi, soon))
        // An unsaved WhatsApp sender shows the name they chose after a "~": anyone can choose "Ravi".
        assertFalse(TrustedReply.fromAsked("~Ravi", "com.whatsapp", ravi, soon))
        assertFalse(TrustedReply.fromAsked("~ Ravi Kumar", "com.whatsapp", ravi, soon))
        assertFalse(TrustedReply.fromAsked("+91 90000 00000 ~Ravi", "com.whatsapp", ravi, soon))
        // The person as the phone names them still matches, shorter or longer.
        assertFalse(TrustedReply.fromAsked("Ravi", "com.whatsapp", ravi, soon))
        assertFalse(TrustedReply.fromAsked("Ravi Kumar Reddy", "com.whatsapp", ravi, soon))
        assertTrue(TrustedReply.fromAsked("ravi kumar", "com.whatsapp", ravi, soon))
    }

    @Test fun a_person_saved_only_as_a_relation_or_a_short_name_still_matches_exactly() {
        // Many elders save their son as "Beta" or their mother as "Amma": that exact contact name is them.
        val beta = ravi.copy(name = "Beta", digits = "")
        assertTrue(TrustedReply.fromAsked("Beta", "com.whatsapp", beta, soon))
        assertTrue(TrustedReply.fromAsked("Amma", "com.whatsapp", ravi.copy(name = "Amma", digits = ""), soon))
        assertTrue(TrustedReply.fromAsked("Om", "com.whatsapp", ravi.copy(name = "Om", digits = ""), soon))
        assertTrue(TrustedReply.fromAsked("రవి", "com.whatsapp", ravi.copy(name = "రవి", digits = ""), soon))
        // But a relation word alone never matches a longer name, nor another relation.
        assertFalse(TrustedReply.fromAsked("Beta", "com.whatsapp", ravi.copy(name = "Ravi Beta"), soon))
        assertFalse(TrustedReply.fromAsked("Beta Office", "com.whatsapp", beta, soon))
        assertFalse(TrustedReply.fromAsked("~Beta", "com.whatsapp", beta, soon))
    }

    @Test fun the_window_edges_and_the_number() {
        assertTrue(TrustedReply.fromAsked("Ravi Kumar", "com.whatsapp", ravi, at))
        assertTrue(TrustedReply.fromAsked("Ravi Kumar", "com.whatsapp", ravi, at + TrustedReply.WINDOW_MS))
        assertFalse(TrustedReply.fromAsked("Ravi Kumar", "com.whatsapp", ravi, at + TrustedReply.WINDOW_MS + 1))
        // The number with or without the country code.
        assertTrue(TrustedReply.fromAsked("098765 43210", "com.whatsapp", ravi, soon))
        assertTrue(TrustedReply.fromAsked("9876543210", "com.whatsapp", ravi, soon))
        // A number saved without digits: a number-only sender never matches.
        assertFalse(TrustedReply.fromAsked("9876543210", "com.whatsapp", ravi.copy(digits = ""), soon))
        assertFalse(TrustedReply.fromAsked("", "com.whatsapp", ravi, soon))
        assertFalse(TrustedReply.fromAsked("  ,Ravi", "com.whatsapp", ravi, soon))
    }

    @Test fun a_record_with_odd_fields_still_decodes_or_is_null() {
        assertNull(TrustedReply.decode(""))
        assertNull(TrustedReply.decode("[]"))
        assertNull(TrustedReply.decode("{\"name\":\"Ravi\"}"))
        val r = AskRecord("रवि \"बेटा\"", "SON", "", "", 5L)
        assertEquals(r, TrustedReply.decode(TrustedReply.encode(r)))
    }
}
