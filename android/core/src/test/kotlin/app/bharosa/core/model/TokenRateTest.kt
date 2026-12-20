package app.bharosa.core.model

import app.bharosa.core.flow.Meter
import app.bharosa.core.flow.MeterSample
import app.bharosa.core.flow.Readout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TokenRateTest {
    @Test fun estimateIsDocumentedAndRough() {
        assertEquals(0, TokenCount.estimate(""))
        assertEquals(1, TokenCount.estimate("ok"))
        assertEquals(10, TokenCount.estimate("{\"recipe\":\"TORCH_ON\",\"confidence\":0.9}"))   // 38 ASCII characters / 4
        assertEquals(3, TokenCount.estimate("టార్చ్"))                                          // 6 characters / 2.5, rounded up
    }

    @Test fun rateFromAReplyLabelledAsAnEstimate() {
        val r = TokenRate.of("x".repeat(80), 1000.0, "Gemma 4 E2B (on phone)")!!
        assertEquals(20, r.outputTokens); assertEquals(1.0, r.seconds); assertTrue(r.estimated)
        assertEquals("20.0 tok/s (estimate)", r.label())
        val counted = TokenRate.of("anything", 500.0, "cloud", reported = 30)!!
        assertFalse(counted.estimated); assertEquals("60.0 tok/s", counted.label())
        assertNull(TokenRate.of(null, 100.0, "x")); assertNull(TokenRate.of("x", 0.0, "x"))
    }

    @Test fun reportedCountsFromTheEndpoint() {
        assertEquals(12, TokenCount.reported("""{"text":"x","outputTokens":12}"""))
        assertEquals(7, TokenCount.reported("""{"text":"x","usage":{"completion_tokens":7}}"""))
        assertEquals(9, TokenCount.reported("""{"text":"x","usageMetadata":{"candidatesTokenCount":9}}"""))
        assertNull(TokenCount.reported("""{"text":"x"}""")); assertNull(TokenCount.reported("not json")); assertNull(TokenCount.reported(null))
    }

    @Test fun readoutAndMeterShowIt() {
        val r = TokenRate.of("x".repeat(80), 1000.0, "g")
        assertTrue(Readout.header(null, null, null, null, null, null, r).endsWith("  ·  Model: 20.0 tok/s (estimate)"))
        assertFalse(Readout.header(null, null, null, null, null).contains("tok/s"))
        val m = Meter()
        val plain = MeterSample(1L, 1, "TORCH_ON", "DONE", 100.0, 90, 90, 0, 0, null, null)
        assertFalse(plain.toJsonLine().contains("tokPerSec"))
        m.add(plain); assertFalse(m.summary().contains("tok/s")); assertNull(m.averageTokensPerSec())
        val rated = plain.copy(request = 2, tokensPerSec = 20.0, tokensEstimated = true)
        assertTrue(rated.toJsonLine().contains(",\"tokPerSec\":20.0,\"tokEstimate\":true"), rated.toJsonLine())
        m.add(rated); m.add(rated.copy(request = 3, tokensPerSec = 10.0))
        assertEquals(15.0 to true, m.averageTokensPerSec())
        assertTrue(m.summary().endsWith("  ·  model 15.0 tok/s (estimate)"), m.summary())
    }
}
