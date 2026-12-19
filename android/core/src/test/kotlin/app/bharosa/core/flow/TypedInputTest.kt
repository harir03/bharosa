package app.bharosa.core.flow

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TypedInputTest {
    @Test fun hardwareEnterSendsOnceOnKeyDown() {
        assertTrue(TypedInput.sends(imeGo = false, key = TypedInput.Key.DOWN))
        assertFalse(TypedInput.sends(imeGo = false, key = TypedInput.Key.UP))
        // some keyboards report Go with a key event too: still once
        assertTrue(TypedInput.sends(imeGo = true, key = TypedInput.Key.DOWN))
        assertFalse(TypedInput.sends(imeGo = true, key = TypedInput.Key.UP))
    }

    @Test fun softGoSendsAndOtherActionsDoNot() {
        assertTrue(TypedInput.sends(imeGo = true, key = null))
        assertFalse(TypedInput.sends(imeGo = false, key = null))
    }

    @Test fun blankBoxSendsNothing() {
        for (b in listOf("", " ", "\n\t ")) assertNull(TypedInput.text(b))
        assertEquals("phone not ringing", TypedInput.text("  phone not ringing "))
    }

    /** Down then up, as scrcpy sends it, makes exactly one request and no NOT_HEARD. */
    @Test fun enterDownThenUpMakesOneRequest() {
        val sent = mutableListOf<String>()
        fun onAction(imeGo: Boolean, key: TypedInput.Key?, box: String) {
            if (TypedInput.sends(imeGo, key)) TypedInput.text(box)?.let { sent += it }
        }
        onAction(false, TypedInput.Key.DOWN, "torch")
        onAction(false, TypedInput.Key.UP, "")          // the box was cleared by the first send
        assertEquals(listOf("torch"), sent)
    }
}
