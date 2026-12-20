package app.bharosa.core.voice

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.Test

class TeluguScriptTest {
    @Test fun plainLettersMoveToDevanagari() {
        assertEquals("नमस्कारं", TeluguScript.toDevanagari("నమస్కారం"))
    }

    @Test fun shortVowelsBecomeLong() {
        assertEquals("एक", TeluguScript.toDevanagari("ఎక"))
        assertEquals("ओक", TeluguScript.toDevanagari("ఒక"))
        assertEquals("के", TeluguScript.toDevanagari("కె"))
        assertEquals("को", TeluguScript.toDevanagari("కొ"))
    }

    @Test fun decomposedAiJoins() {
        assertEquals("कै", TeluguScript.toDevanagari("క\u0C46\u0C56"))
        assertEquals("कै", TeluguScript.toDevanagari("కై"))
    }

    @Test fun digitsAndOtherScriptsPass() {
        assertEquals("12 ok, फोन", TeluguScript.toDevanagari("౧౨ ok, ఫోన"))
        assertEquals("Hello", TeluguScript.toDevanagari("Hello"))
        assertEquals("नमस्ते", TeluguScript.toDevanagari("नमस्ते"))
    }

    @Test fun detectsTelugu() {
        assertTrue(TeluguScript.hasTelugu("ok నేను"))
        assertFalse(TeluguScript.hasTelugu("ok नमस्ते"))
    }

    @Test fun noTeluguLeftInOutput() {
        val all = (0x0C00..0x0C7F).joinToString("") { it.toChar().toString() }
        assertFalse(TeluguScript.hasTelugu(TeluguScript.toDevanagari(all)))
    }
}
