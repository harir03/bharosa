package app.bharosa.core.security

import app.bharosa.core.access.Box
import app.bharosa.core.access.GuideEnd
import app.bharosa.core.access.GuideJob
import app.bharosa.core.access.GuideNext
import app.bharosa.core.access.Node
import app.bharosa.core.access.Screen
import app.bharosa.core.access.WindowKind
import app.bharosa.core.check.AiCheck
import app.bharosa.core.entry.SharedUri
import app.bharosa.core.explain.ExplainWords
import app.bharosa.core.notify.ReadAloud
import app.bharosa.core.read.ReadWords
import app.bharosa.core.setup.Perm
import app.bharosa.core.setup.PermissionGuides
import app.bharosa.core.trusted.TrustedMessage
import app.bharosa.core.voice.MicGate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The fixes from docs/SECURITY_REVIEW_remake.md (20 Dec). */
class SecurityReviewTest {

    // ---- S1: "read this" and read-aloud never say a code or private details -------------

    @Test fun codesNextToADashOrColonOrSplitInTwoAreHidden() {
        val h = "(code)"
        assertEquals("(code) is your Google verification code.", ReadAloud.hideCodes("482913 is your Google verification code.", h))
        assertEquals("G-(code) is your Google verification code.", ReadAloud.hideCodes("G-482913 is your Google verification code.", h))
        assertEquals("Your OTP:(code). Do not share.", ReadAloud.hideCodes("Your OTP:482913. Do not share.", h))
        assertEquals("Login code (code)", ReadAloud.hideCodes("Login code 482 913", h))
        assertEquals("OTP (code) for txn", ReadAloud.hideCodes("OTP 482-913 for txn", h))
        assertEquals("आपका ओटीपी (कोड) है", ReadAloud.hideCodes("आपका ओटीपी 4821 है", "(कोड)"))
        assertEquals("మీ ఓటీపీ (code)", ReadAloud.hideCodes("మీ ఓటీపీ 739201", h))
        // No code words: numbers stay (times, years, gates).
        assertEquals("Meet at 1030 in 2027, gate 4521", ReadAloud.hideCodes("Meet at 1030 in 2027, gate 4521", h))
    }

    @Test fun readThisRefusesMoneyAppsAndCardAccountOrPasswordScreens() {
        assertFalse(ReadAloud.screenMayBeRead("Balance ₹1,200", moneyApp = true))
        assertFalse(ReadAloud.screenMayBeRead("Card number 4111 1111 1111 1111\nCVV", moneyApp = false))
        assertFalse(ReadAloud.screenMayBeRead("Account number 001234567890 IFSC SBIN0000123", moneyApp = false))
        assertFalse(ReadAloud.screenMayBeRead("Enter your Aadhaar", moneyApp = false))
        assertFalse(ReadAloud.screenMayBeRead("आपका आधार नंबर", moneyApp = false))
        assertFalse(ReadAloud.screenMayBeRead("మీ ఆధార్ నంబర్", moneyApp = false))
        assertFalse(ReadAloud.screenMayBeRead(null, moneyApp = false))
        // A chat or an OTP message may be read (the code itself is hidden by hideCodes).
        assertTrue(ReadAloud.screenMayBeRead("Ravi: come home by 6\nAmma: ok", moneyApp = false))
        assertTrue(ReadAloud.screenMayBeRead("482913 is your OTP. Do not share it.", moneyApp = false))
    }

    @Test fun readThisSaysWhyInThreeLanguages() {
        val money = ReadWords.screenRefusal("anything", moneyApp = true)!!
        assertEquals(ExplainWords.MONEY_APP.en, money.en); assertEquals(ExplainWords.MONEY_APP.te, money.te)
        val priv = ReadWords.screenRefusal("CVV 123", moneyApp = false)!!
        assertEquals(ExplainWords.PRIVATE.hi, priv.hi)
        assertNull(ReadWords.screenRefusal("hello", moneyApp = false))
        assertNull(ReadWords.screenRefusal(null, moneyApp = false))
    }

    // ---- S5: the message for a trusted person never carries a code ------------------------

    @Test fun trustedMessageHidesCodesInEveryForm() {
        for (m in listOf("G-482913 is your Google verification code", "Your login code is 482 913", "Use MPIN 4821 now",
                "Do not share 739201 with anyone", "OTP:482913")) {
            val q = TrustedMessage.quote(m)
            assertFalse(Regex("\\d{3}").containsMatchIn(q.replace("••••", "")), "$m -> $q")
            assertTrue("••••" in q, q)
        }
        // The scammer's phone number stays, so the trusted person can look it up.
        assertTrue("9876543210" in TrustedMessage.quote("Share OTP 482913 now. Call 9876543210"))
        assertEquals("Meet at 1030 near gate 4521", TrustedMessage.quote("Meet  at 1030\nnear gate 4521"))
    }

    // ---- S3: a shared "picture" is only another app's content:// address --------------------

    @Test fun sharedPictureAddressesAreChecked() {
        val own = "app.bharosa"
        assertTrue(SharedUri.acceptable("content", "com.google.android.apps.photos.contentprovider", own))
        assertTrue(SharedUri.acceptable("content", "media", own))
        assertTrue(SharedUri.acceptable("CONTENT", "com.whatsapp.provider.media", own))
        // Bharosa's own private files and providers.
        assertFalse(SharedUri.acceptable("file", "", own))
        assertFalse(SharedUri.acceptable("file", null, own))
        assertFalse(SharedUri.acceptable("content", "app.bharosa.files", own))
        assertFalse(SharedUri.acceptable("content", "app.bharosa", own))
        // Personal data Bharosa can read with its own permissions, never a picture.
        assertFalse(SharedUri.acceptable("content", "com.android.contacts", own))
        assertFalse(SharedUri.acceptable("content", "10@com.android.contacts", own))
        assertFalse(SharedUri.acceptable("content", "com.android.calendar", own))
        assertFalse(SharedUri.acceptable("content", "sms", own))
        assertFalse(SharedUri.acceptable("http", "example.com", own))
        assertFalse(SharedUri.acceptable(null, null, own))
        assertFalse(SharedUri.acceptable("content", "", own))
    }

    @Test fun onlyPictureBytesAreEverAttached() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0x10, 'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0, 1)
        assertTrue(AiCheck.isImage(jpeg))
        assertFalse(AiCheck.isImage("{\"t\":1,\"said\":\"turn on the torch\"}\n".toByteArray()))
        assertFalse(AiCheck.isImage(ByteArray(4)))
    }

    // ---- S2: nobody else's words are read aloud while a mic listens -------------------------

    @Test fun micGateOpensClosesAndTimesOut() {
        val g = MicGate(maxOpenMs = 1_000)
        assertFalse(g.listening(0))
        g.open("ear", 100)
        assertTrue(g.listening(500))
        g.open("step-task", 600)
        g.close("ear")
        assertTrue(g.listening(700), "another mic is still open")
        g.close("step-task")
        assertFalse(g.listening(800))
        // A listener that never closed stops counting after the limit.
        g.open("dead", 1_000)
        assertTrue(g.listening(1_900))
        assertFalse(g.listening(2_000))
        assertTrue(MicGate.MAX_OPEN_MS > 10_000, "longer than any one listen")
    }

    // ---- S4: the onboarding pointer only points at Bharosa's own permission dialog -----------

    private fun dialog(title: String, vararg buttons: String): Screen {
        val nodes = mutableListOf(Node(className = "FrameLayout", box = Box(0, 0, 1080, 2400)), Node(text = title, parent = 0, box = Box(40, 900, 1000, 1000)))
        buttons.forEachIndexed { i, b -> nodes += Node(text = b, clickable = true, parent = 0, box = Box(40, 1100 + i * 150, 1000, 1240 + i * 150)) }
        return Screen("com.google.android.permissioncontroller", WindowKind.APP, false, true, nodes)
    }

    @Test fun permissionPointerWaitsOnAnotherAppsDialog() {
        val g = GuideJob(PermissionGuides.dialog(Perm.CONTACTS), 0)
        assertIs<GuideNext.Wait>(g.onScreen(dialog("Allow ShadyCleaner to access your contacts?", "Allow", "Don't allow"), 10))
        val s = assertIs<GuideNext.Show>(g.onScreen(dialog("Allow Bharosa to access your contacts?", "Allow", "Don't allow"), 20))
        assertEquals("Allow", s.target?.label)
        // From onboarding (forStep), with the app's name as the plan has it.
        assertEquals(listOf("Bharosa"), PermissionGuides.forStep(app.bharosa.core.setup.PlanStep.MIC, "Bharosa")!!.mustShow)
        assertTrue(GuideEnd.entries.isNotEmpty())
    }
}
