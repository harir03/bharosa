package app.bharosa.core.notify

import app.bharosa.core.flow.Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ReadAloudTest {
    private fun d(pkg: String, sender: String?, text: String?, lang: String = "en", sms: String? = null) =
        ReadAloud.decide(pkg, sender, text, lang, sms)

    private fun quiet(pkg: String, sender: String?, text: String?, why: ReadAloud.Skip) {
        val r = d(pkg, sender, text)
        assertIs<ReadAloud.Decision.Quiet>(r, "$sender: $text")
        assertEquals(why, r.why, "$sender: $text")
    }

    @Test fun readsAFamilyMessageAsSenderSays() {
        val r = d("com.whatsapp", "Ravi", "Reached home safely, call you at night")
        assertIs<ReadAloud.Decision.Read>(r)
        assertEquals("Ravi says: Reached home safely, call you at night", r.line.en)
        assertEquals("Ravi का संदेश: Reached home safely, call you at night", r.line.hi)
        assertEquals("Ravi నుంచి సందేశం: Reached home safely, call you at night", r.line.te)
    }

    @Test fun onlyWhatsAppAndSmsApps() {
        quiet("com.google.android.gm", "Ravi", "hello", ReadAloud.Skip.NOT_A_MESSAGE_APP)
        quiet("com.instagram.android", "x", "hello", ReadAloud.Skip.NOT_A_MESSAGE_APP)
        assertIs<ReadAloud.Decision.Read>(d("com.foo.sms", "Ravi", "hello", sms = "com.foo.sms"), "the phone's default SMS app counts")
        assertIs<ReadAloud.Decision.Read>(d("com.google.android.apps.messaging", "Latha", "Lunch ready"))
    }

    @Test fun neverReadsCodesPasswordsOrPins() {
        val codes = listOf(
            "482913 is your OTP for login. Do not share it with anyone.",
            "Your verification code is 5521",
            "Use 8841 to sign in",
            "Your password has been reset",
            "आपका ओटीपी 4821 है",
            "आपका पासवर्ड बदल दिया गया है",
            "మీ ఓటీపీ 7712",
            "మీ పిన్ మార్చబడింది",
            "UPI PIN set successfully",
        )
        for (t in codes) quiet("com.google.android.apps.messaging", "Ravi", t, ReadAloud.Skip.CODE_OR_PASSWORD)
    }

    @Test fun neverReadsBankOrPaymentAlerts() {
        val money = listOf(
            "Rs.5000 debited from A/c XX1234 on 20-Dec",
            "INR 2,000 credited to your account",
            "Avl Bal is 12,500.00",
            "₹ 300 paid to Ramesh via UPI",
            "आपके खाते से 500 रुपये डेबिट हुए",
            "మీ ఖాతా నుంచి డబ్బు డెబిట్ అయింది",
        )
        for (t in money) {
            // An account number can look like a code too; either way it is never read.
            val r = d("com.whatsapp", "Ravi", t)
            assertIs<ReadAloud.Decision.Quiet>(r, t)
            assertTrue(r.why == ReadAloud.Skip.MONEY || r.why == ReadAloud.Skip.CODE_OR_PASSWORD, t)
        }
        quiet("com.whatsapp", "Ravi", "Payment received for the order", ReadAloud.Skip.MONEY)
    }

    @Test fun businessSendersAreSkipped() {
        quiet("com.android.mms", "VM-HDFCBK", "Happy new year from us", ReadAloud.Skip.BUSINESS_SENDER)
        quiet("com.android.mms", "AD-SBIINB-S", "Visit branch", ReadAloud.Skip.BUSINESS_SENDER)
        quiet("com.android.mms", "56767", "Offer", ReadAloud.Skip.BUSINESS_SENDER)
        quiet("com.whatsapp", "HDFC Bank", "Season's greetings", ReadAloud.Skip.MONEY)
        assertIs<ReadAloud.Decision.Read>(d("com.whatsapp", "SURESH", "Hi"), "a contact in capitals is a person")
    }

    @Test fun yearsAndPlainNumbersAreNotCodes() {
        assertIs<ReadAloud.Decision.Read>(d("com.whatsapp", "Ravi", "Happy new year 2027!"))
        assertIs<ReadAloud.Decision.Read>(d("com.whatsapp", "Ravi", "My new number is 9876543210"))
        assertTrue(ReadAloud.isCodeOrPassword("come at 1030"), "a lone 4-digit number may be a code: stay quiet")
    }

    @Test fun emptyAndSummariesAreQuiet() {
        quiet("com.whatsapp", "Ravi", "  ", ReadAloud.Skip.EMPTY)
        quiet("com.whatsapp", "Ravi", null, ReadAloud.Skip.EMPTY)
        assertEquals(ReadAloud.Skip.GROUP_SUMMARY, (ReadAloud.decide("com.whatsapp", "WhatsApp", "3 new messages", "en", null, groupSummary = true)
            as ReadAloud.Decision.Quiet).why)
    }

    @Test fun linksAreSaidAsALinkAndLongTextIsCut() {
        val r = d("com.whatsapp", "Ravi", "See this https://bit.ly/x9 and www.example.com/page") as ReadAloud.Decision.Read
        assertEquals("Ravi says: See this a link and a link", r.line.en)
        assertTrue("एक लिंक" in r.line.hi && "ఒక లింక్" in r.line.te)
        assertFalse("bit.ly" in r.line.hi)
        val long = d("com.whatsapp", "Ravi", "word ".repeat(200)) as ReadAloud.Decision.Read
        assertTrue(long.line.en.length < ReadAloud.MAX_CHARS + 30)
        assertTrue(long.line.en.endsWith("…"))
        val noName = d("com.whatsapp", null, "hello") as ReadAloud.Decision.Read
        assertEquals("New message: hello", noName.line.en)
    }

    @Test fun readingAloudHidesCodes() {
        assertEquals("Your OTP is (code) for login", ReadAloud.hideCodes("Your OTP is 482913 for login", "(code)"))
        assertEquals("आपका ओटीपी (कोड) है", ReadAloud.hideCodes("आपका ओटीपी 4821 है", "(कोड)"))
        assertEquals("Meet at 1030 in 2027", ReadAloud.hideCodes("Meet at 1030 in 2027", "(code)"))
    }

    @Test fun quietOnCallsSilentAndDoNotDisturb() {
        assertFalse(ReadAloud.quietTime(ringerNormal = true, inCall = false, dndOn = false))
        assertTrue(ReadAloud.quietTime(ringerNormal = false, inCall = false, dndOn = false))
        assertTrue(ReadAloud.quietTime(ringerNormal = true, inCall = true, dndOn = false))
        assertTrue(ReadAloud.quietTime(ringerNormal = true, inCall = false, dndOn = true))
    }

    @Test fun queueDropsRepeatsAndOldestAndClears() {
        val q = ReadQueue(max = 2)
        val w = Words("a", "b", "c")
        assertTrue(q.offer("k1", w))
        assertFalse(q.offer("k1", w), "same notification twice")
        assertTrue(q.offer("k2", w))
        assertTrue(q.offer("k3", w))
        assertEquals(2, q.size)
        q.next()
        assertFalse(q.offer("k2", w), "just read; WhatsApp posted it again")
        q.clear()
        assertEquals(0, q.size)
        assertEquals(null, q.next())
        assertTrue(ReadAloud.TURNED_ON.en.isNotBlank() && ReadAloud.TURNED_ON.hi.isNotBlank() && ReadAloud.TURNED_ON.te.isNotBlank())
    }
}
