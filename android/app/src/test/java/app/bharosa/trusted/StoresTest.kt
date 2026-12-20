package app.bharosa.trusted

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.AlarmClock
import app.bharosa.core.fix.TimerPlan
import app.bharosa.core.trusted.Channel
import app.bharosa.core.trusted.Relation
import app.bharosa.core.trusted.TrustedPerson
import app.bharosa.recipes.FamilyBook
import app.bharosa.recipes.PhoneIntents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** One picked contact row, as the system picker hands it over. */
class OneContact : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor =
        MatrixCursor(projection!!).apply { if (row != null) addRow(row!!) }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    companion object { var row: Array<Any?>? = null }
}

/** The app-side stores (trusted people, family numbers) and the dial and timer intents. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoresTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test fun trustedPeopleSurviveANewStoreAndKeepTheirOrder() {
        val s = TrustedStore(app)
        assertTrue(s.load().isEmpty())
        s.add(TrustedPerson("Ravi", Relation.SON, Channel.WHATSAPP, "+91 98765 43210"))
        s.add(TrustedPerson("Lata", Relation.DAUGHTER, Channel.SMS, "98480 22338"))
        s.move(1, 0)
        val again = TrustedStore(app).load()
        assertEquals(listOf("Lata", "Ravi"), again.people.map { it.name })
        assertEquals(Channel.SMS, again.people[0].channel)
        TrustedStore(app).remove(0)
        assertEquals(listOf("Ravi"), TrustedStore(app).load().people.map { it.name })
    }

    @Test fun aPickedContactBecomesATrustedPersonBySmsWhenThereIsNoWhatsApp() {
        Robolectric.setupContentProvider(OneContact::class.java, "test.contacts")
        val data = Intent().setData(Uri.parse("content://test.contacts/data/7"))
        OneContact.row = arrayOf(" Ravi Son ", " +91 98765 43210 ")
        val p = ContactPick.person(app, data)!!
        assertEquals("Ravi Son", p.name)
        assertEquals(Relation.SON, p.relation)
        assertEquals(Channel.SMS, p.channel)
        assertEquals("+91 98765 43210", p.phone)
        OneContact.row = arrayOf(null, "98480 22338")
        assertEquals("98480 22338", ContactPick.person(app, data)!!.name)
        assertEquals(Relation.OTHER, ContactPick.person(app, data)!!.relation)
        OneContact.row = arrayOf("Ravi", "no number")
        assertNull(ContactPick.person(app, data))
        OneContact.row = null
        assertNull(ContactPick.person(app, data))
        assertNull(ContactPick.person(app, null))
        assertNull(ContactPick.person(app, Intent()))
    }

    @Test fun familyNumbersAreCleanedAndLookedUpByAnyCase() {
        assertTrue(FamilyBook.put(app, " Son ", "+91 98765-43210"))
        assertEquals("+919876543210", FamilyBook.get(app, "SON"))
        assertFalse(FamilyBook.put(app, "daughter", "12345"))
        assertNull(FamilyBook.get(app, "daughter"))
        assertEquals(mapOf("son" to "+919876543210"), FamilyBook.all(app))
        FamilyBook.remove(app, "son ")
        assertNull(FamilyBook.get(app, "son"))
    }

    @Test fun callingOnlyOpensTheDialerAndTheTimerCarriesItsLength() {
        val d = PhoneIntents.dial("+91 98765 43210")
        assertEquals(Intent.ACTION_DIAL, d.action)
        assertEquals("+91 98765 43210", d.data!!.schemeSpecificPart)
        assertFalse(d.action == Intent.ACTION_CALL)
        val t = PhoneIntents.timer(TimerPlan(300))
        assertEquals(AlarmClock.ACTION_SET_TIMER, t.action)
        assertEquals(300, t.getIntExtra(AlarmClock.EXTRA_LENGTH, -1))
        assertTrue(t.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false))
        assertEquals(AlarmClock.ACTION_DISMISS_TIMER, PhoneIntents.dismissTimer().action)
        assertEquals(listOf("android.settings.INPUT_METHOD_SUBTYPE_SETTINGS", "android.settings.INPUT_METHOD_SETTINGS", "android.settings.LOCALE_SETTINGS"),
            PhoneIntents.keyboardLanguages("com.google/.Ime").map { it.action })
        assertEquals(2, PhoneIntents.keyboardLanguages(null).size)
    }
}
