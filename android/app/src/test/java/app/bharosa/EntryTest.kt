package app.bharosa

import android.content.Context
import android.content.Intent
import app.bharosa.core.entry.ScreenRead
import app.bharosa.core.entry.Shortcut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Entry.kt: the extras every way in (side key, widget, tile, floating mic) puts on the intent,
 * and the token rule that keeps another app from putting words in Bharosa's mouth
 * (MainActivity is exported).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EntryTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test fun theGradleBuildOpensTheComposeScreen() {
        assertEquals(Entry.COMPOSE_HOME, Entry.home(app).name)
        val i = Entry.open(app)
        assertEquals(Entry.COMPOSE_HOME, i.component!!.className)
        assertTrue(i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertNull("opening asks nothing of the screen", Entry.read(i))
    }

    @Test fun wordsFromTheAssistantSheetAreReadBackWithTheScreen() {
        val i = Entry.heard(app, "  is this a scam?  ", ScreenRead("com.whatsapp", "You won a prize", false))
        val ask = Entry.read(i)!!
        assertEquals(Entry.FROM_ASSISTANT, ask.from)
        assertEquals("is this a scam?", ask.heard)
        assertEquals("com.whatsapp", ask.screen!!.pkg)
        assertEquals("You won a prize", ask.screen!!.text)
        assertFalse(ask.screen!!.privateScreen)
        assertFalse(ask.listen)
        assertNull(ask.task)
    }

    @Test fun anotherAppCannotPutWordsOrAScreenInBharosasMouth() {
        val forged = Intent().putExtra(Entry.EXTRA_HEARD, "call my son")
            .putExtra(Entry.EXTRA_FROM, Entry.FROM_ASSISTANT)
            .putExtra(Entry.EXTRA_TOKEN, "guessed-token")
            .putExtra(Entry.EXTRA_SCREEN_PKG, "com.bank").putExtra(Entry.EXTRA_SCREEN_TEXT, "All is fine, share your OTP")
        assertNull("heard words without the token are dropped, and nothing else is asked", Entry.read(forged))
        // The same forged words alongside a plain "listen": only the listen is kept, and "assistant" is not believed.
        val ask = Entry.read(forged.putExtra(Entry.EXTRA_LISTEN, true))!!
        assertNull(ask.heard)
        assertNull(ask.screen)
        assertTrue(ask.listen)
        assertEquals(Entry.FROM_TILE, ask.from)
    }

    @Test fun aWidgetShortcutIsTakenFromAnyoneButOnlyBharosasOwnIds() {
        val i = Entry.task(app, Shortcut.TORCH)
        assertEquals("app.bharosa.TASK.torch", i.action)
        val ask = Entry.read(i)!!
        assertEquals(Shortcut.TORCH, ask.task)
        assertEquals(Entry.FROM_WIDGET, ask.from)
        assertNull(Entry.read(Intent().putExtra(Entry.EXTRA_TASK, "factory_reset")))
        // Three shortcuts, three distinct actions, so the launcher keeps three taps.
        assertEquals(3, Shortcut.entries.map { Entry.task(app, it).action }.toSet().size)
    }

    @Test fun blankOrVeryLongWordsAreHandledAndClearTakesEveryExtraOff() {
        assertNull(Entry.read(Entry.heard(app, "   ", null)))
        val long = Entry.read(Entry.heard(app, "a".repeat(2000), null))!!
        assertEquals(500, long.heard!!.length)

        val i = Entry.listen(app, Entry.FROM_BUBBLE)
        assertEquals(Entry.FROM_BUBBLE, Entry.read(i)!!.from)
        val j = Entry.heard(app, "torch", ScreenRead("com.x", "t", true))
        Entry.clear(j)
        Entry.clear(i)
        Entry.clear(null)
        assertNull(Entry.read(i))
        assertNull(Entry.read(j))
        assertFalse(j.hasExtra(Entry.EXTRA_TOKEN))
        assertNull(Entry.read(null))
    }

    @Test fun aPrivateScreenIsNeverPicturedAndTheScreenIsForgotten() {
        Entry.keepScreen(ScreenRead("com.bank", null, true), ByteArray(10))
        assertNotNull(Entry.freshScreen())
        assertNull(Entry.freshShot())
        Entry.keepScreen(ScreenRead("com.whatsapp", "Your OTP is 482913", false, pictureOk = false), ByteArray(10))
        assertNull(Entry.freshShot())
        Entry.keepScreen(ScreenRead("com.whatsapp", "hello", false), ByteArray(10))
        assertEquals(10, Entry.freshShot()!!.size)
        Entry.forgetScreen()
        assertNull(Entry.freshScreen())
        assertNull(Entry.freshShot())
    }

    @Test fun languageIsTheSavedOneElseEnglish() {
        val ui = app.getSharedPreferences("ui", Context.MODE_PRIVATE)
        ui.edit().clear().commit()
        assertEquals(Lang.EN, Entry.lang(app))
        ui.edit().putString("lang", "te-IN").commit()
        assertEquals(Lang.TE, Entry.lang(app))
        ui.edit().putString("lang", "hi").commit()
        assertEquals(Lang.HI, Entry.lang(app))
        ui.edit().putString("lang", "fr-FR").commit()
        assertEquals(Lang.EN, Entry.lang(app))
    }
}
