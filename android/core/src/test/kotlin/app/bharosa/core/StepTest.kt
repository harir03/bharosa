package app.bharosa.core

import kotlin.test.Test
import kotlin.test.assertEquals

class StepTest {
    @Test fun jsonLineEscapesAndKeepsIndicText() {
        val s = Step(1000, Stage.HEARD, "ఫోన్ \"మోగట్లేదు\"\n", ms = 1.25, lang = "te-IN")
        assertEquals(
            "{\"t\":1000,\"stage\":\"HEARD\",\"text\":\"ఫోన్ \\\"మోగట్లేదు\\\"\\n\",\"ms\":1.3,\"lang\":\"te-IN\",\"cloudCalls\":0}",
            s.toJsonLine(),
        )
    }
}
