package app.bharosa.core.ui

import app.bharosa.core.ui.MicGesture.Act
import kotlin.test.Test
import kotlin.test.assertEquals

class MicGestureTest {
    @Test fun tapStartsAndKeepsListening() {
        assertEquals(Act.START, MicGesture.onPress(listening = false))
        assertEquals(Act.NONE, MicGesture.onRelease(wasListeningAtPress = false, heldMs = 120))
    }

    @Test fun holdIsPushToTalk() {
        assertEquals(Act.START, MicGesture.onPress(false))
        assertEquals(Act.FINISH, MicGesture.onRelease(false, MicGesture.HOLD_MS))
        assertEquals(Act.FINISH, MicGesture.onRelease(false, 4000))
    }

    @Test fun tapWhileListeningIsStop() {
        assertEquals(Act.NONE, MicGesture.onPress(listening = true))
        assertEquals(Act.FINISH, MicGesture.onRelease(wasListeningAtPress = true, heldMs = 80))
    }
}
