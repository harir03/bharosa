package app.bharosa.core.flow

import app.bharosa.core.Ladder
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RefusedWiringTest {
    private val ladder = Ladder.keywordsOnly()

    @Test fun aRefusalIsMarkedRefused() {
        for (t in listOf("don't turn on the torch", "torch mat jalao", "torch vaddu", "volume mat badhao")) {
            val c = LadderTrace.choose(ladder, t, hot = false)
            assertTrue(c.picks.isEmpty(), t)
            assertTrue(c.refused, t)
        }
    }

    @Test fun aMissIsNotARefusal() {
        val c = LadderTrace.choose(ladder, "what is the weather", hot = false)
        assertTrue(c.picks.isEmpty())
        assertFalse(c.refused)
    }

    @Test fun aFaultWithNotIsStillARequest() {
        val c = LadderTrace.choose(ladder, "my calls are not ringing", hot = false)
        assertTrue(c.picks.isNotEmpty())
        assertFalse(c.refused)
    }
}
