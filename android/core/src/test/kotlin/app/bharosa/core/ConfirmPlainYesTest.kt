package app.bharosa.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Review N8: plain yeses that repeat the question's verb read YES; NO still wins. */
class ConfirmPlainYesTest {
    @Test fun verbRepeatingYesesAreYes() {
        for (t in listOf("haan jala do", "badha do", "khol do", "haan khol do", "veyyandi", "వేయండి", "penchandi",
                "turn it on", "yes turn it on", "kardo", "చెయ్యి", "హా", "chalega", "of course", "yup", "haan ji kar do")) {
            assertEquals(Confirm.Answer.YES, Confirm.read(t), t)
        }
    }

    /** Never YES; most read NO, a Telugu polite "don't" like veyyakandi reads UNCLEAR, which is also safe. */
    @Test fun noStillWins() {
        for (t in listOf("mat jala do", "jala do nahi", "badha do mat", "veyyakandi", "don't turn it on", "khol do? nahi")) {
            assertNotEquals(Confirm.Answer.YES, Confirm.read(t), t)
        }
    }
}
