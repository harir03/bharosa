package app.bharosa.core.fix

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DisplayTest {
    @Test fun fontScale() {
        val small = Display.decideFont(FontState(1.0f, true))
        assertTrue(small.fault)
        assertEquals(listOf<DisplayChange>(DisplayChange.SetFontScale(1.3f)), small.changes)
        assertNull(small.blockedBy)
        assertFalse(Display.decideFont(FontState(1.15f, true)).fault)
        assertFalse(Display.decideFont(FontState(1.3f, false)).fault)
        assertNull(Display.decideFont(FontState(1.3f, false)).blockedBy)  // no fault, nothing to ask
        assertEquals(Permission.WRITE_SETTINGS, Display.decideFont(FontState(0.85f, false)).blockedBy)
    }

    @Test fun fontVerifyAndUndo() {
        assertEquals(Result.PASS, Display.verifyFont(FontState(1.3f, true)).result)
        assertEquals(Result.FAIL, Display.verifyFont(FontState(1.0f, true)).result)
        assertEquals(listOf<DisplayChange>(DisplayChange.SetFontScale(0.9f)), Display.undoFont(FontState(0.9f, true), FontState(1.3f, true)))
        assertTrue(Display.undoFont(FontState(1.3f, true), FontState(1.3f, true)).isEmpty())
    }

    @Test fun screenCombinations() {
        for (auto in listOf(false, true)) for (b in listOf(10, 79, 80, 255)) for (t in listOf(15_000, 29_999, 30_000, 120_000)) for (w in listOf(true, false)) {
            val s = ScreenState(auto, b, t, w)
            val p = Display.decideScreen(s)
            val dim = !auto && b < 80
            val quick = t < 30_000
            assertEquals(dim || quick, p.fault, "$s")
            assertEquals(dim, DisplayChange.SetBrightness(200) in p.changes, "$s")
            assertEquals(quick, DisplayChange.SetTimeout(60_000) in p.changes, "$s")
            assertEquals(p.fault && !w, p.blockedBy == Permission.WRITE_SETTINGS, "$s")
            p.say.all().forEach { assertTrue(it.isNotBlank()) }
            // Applying the changes makes verify pass, and undo restores the values the fix changed.
            var after = s
            for (c in p.changes) after = when (c) {
                is DisplayChange.SetBrightness -> after.copy(brightness = c.to)
                is DisplayChange.SetTimeout -> after.copy(timeoutMs = c.ms)
                is DisplayChange.SetFontScale -> after
            }
            assertEquals(Result.PASS, Display.verifyScreen(after).result, "$s")
            var undone = after
            for (c in Display.undoScreen(s, after)) undone = when (c) {
                is DisplayChange.SetBrightness -> undone.copy(brightness = c.to)
                is DisplayChange.SetTimeout -> undone.copy(timeoutMs = c.ms)
                is DisplayChange.SetFontScale -> undone
            }
            assertEquals(s, undone, "$s")
        }
    }

    @Test fun screenSayNamesSeconds() {
        assertTrue(Display.decideScreen(ScreenState(true, 200, 15_000, true)).say.en.contains("15 seconds"))
        assertTrue(Display.decideScreen(ScreenState(false, 20, 15_000, true)).say.en.contains("brightness"))
        val v = Display.verifyScreen(ScreenState(false, 20, 60_000, true))
        assertEquals(Result.FAIL, v.result)
        assertTrue(v.readout.single().contains("DIM"))
    }
}
