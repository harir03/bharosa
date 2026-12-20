package app.bharosa.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class HomeStatusTest {
    @Test fun readyWhenIdleAndOffline() {
        val c = HomeStatus.chip(Phase.IDLE, cloud = false, langTag = "te-IN")
        assertEquals("READY", c.text); assertEquals(Tone.GOOD, c.tone)
    }

    @Test fun cloudIsAlwaysShownWhenIdle() {
        val c = HomeStatus.chip(Phase.DONE, cloud = true, langTag = "en-IN")
        assertEquals("CLOUD AI · USES INTERNET", c.text); assertEquals(Tone.WARN, c.tone)
        assertEquals(Tone.WARN, HomeStatus.chip(Phase.THINKING, true, "en-IN").tone)
    }

    @Test fun listeningNamesTheLanguage() {
        assertEquals("LISTENING · TE", HomeStatus.chip(Phase.LISTENING, false, "te-IN").text)
        assertEquals("LISTENING · HI", HomeStatus.chip(Phase.LISTENING, true, "hi-IN").text)
    }

    @Test fun askingWaitsForYes() {
        val c = HomeStatus.chip(Phase.ASKING, false, "hi-IN")
        assertEquals(Tone.WARN, c.tone)
        assertEquals("आपकी हाँ का इंतज़ार", c.say.get("hi-IN"))
    }
}
