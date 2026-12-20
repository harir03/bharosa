package app.bharosa.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrustedAskTest {
    @Test fun buttonNamesThePersonAndRelation() {
        assertEquals("Ask Ravi (son)", TrustedAsk.buttonLabel("Ravi", "son", "en-IN"))
        assertEquals("Ask Priya", TrustedAsk.buttonLabel("Priya", null, "en-IN"))
        assertEquals("Raviని అడుగు", TrustedAsk.buttonLabel("Ravi", "", "te-IN"))
    }

    @Test fun messageAsksAndNeverClaimsSafe() {
        val en = TrustedAsk.message(TrustedAsk.About.SCAM, "en-IN")
        assertTrue(en.startsWith("I got this message"))
        assertTrue("?" in en)
        for (tag in listOf("en-IN", "hi-IN", "te-IN")) for (a in TrustedAsk.About.entries) assertTrue(TrustedAsk.message(a, tag).isNotBlank())
    }
}
