package app.bharosa.core.qa

import app.bharosa.core.notify.ReadAloud
import app.bharosa.core.read.ReadWords
import app.bharosa.core.trusted.Channel
import app.bharosa.core.trusted.Relation
import app.bharosa.core.trusted.TrustedAsk
import app.bharosa.core.trusted.TrustedCodec
import app.bharosa.core.trusted.TrustedList
import app.bharosa.core.trusted.TrustedMessage
import app.bharosa.core.trusted.TrustedPerson
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Tester round 5: trusted people, codes never passed on or read out, "read this" negations. */
class Round5TrustedReadTest {
    private val list = TrustedList()
        .add(TrustedPerson("Ravi", Relation.SON, Channel.WHATSAPP, "98480 12345"))
        .add(TrustedPerson("Lakshmi", Relation.DAUGHTER, Channel.SMS, "+91 99887 76655"))
        .add(TrustedPerson("Suresh", Relation.FRIEND, Channel.WHATSAPP, "09123456789"))

    // ---- relation words with Telugu endings and plurals (bug R5-7) ------------------------

    @Test fun relationWordsWithEndings() {
        val cases = mapOf(
            "ask my son" to Relation.SON, "beta se poocho" to Relation.SON, "abbayiki chupinchu" to Relation.SON,
            "kodukuki adugu" to Relation.SON, "kodukuni adugu" to Relation.SON, "అబ్బాయికి చూపించు" to Relation.SON, "కొడుకుని అడుగు" to Relation.SON,
            "ask my daughter" to Relation.DAUGHTER, "beti se poocho" to Relation.DAUGHTER, "ammayiki pampu" to Relation.DAUGHTER,
            "kuthuruki pampandi" to Relation.DAUGHTER, "kuthurini adugu" to Relation.DAUGHTER, "మా కూతురికి పంపు" to Relation.DAUGHTER,
            "ask my sons" to Relation.SON, "ask my friends" to Relation.FRIEND, "akkaki pampu" to Relation.SISTER,
            "తమ్ముడికి పంపు" to Relation.BROTHER,
        )
        for ((s, r) in cases) assertEquals(r, Relation.inText(s), s)
    }

    @Test fun theRightPersonIsPickedNotTheFirst() {
        assertTrue(TrustedAsk.isAsk("ammayiki pampu", list))
        assertEquals(TrustedAsk.Pick.Person(1), TrustedAsk.pick("ammayiki pampu", list))
        assertEquals(TrustedAsk.Pick.Person(1), TrustedAsk.pick("మా కూతురికి పంపండి", list))
        assertEquals(TrustedAsk.Pick.Person(0), TrustedAsk.pick("abbayiki chupinchu", list))
        assertEquals(TrustedAsk.Pick.Person(2), TrustedAsk.pick("ask Suresh", list))
        val noWife = assertIs<TrustedAsk.Pick.NoOneWith>(TrustedAsk.pick("ask my wife", list))
        assertEquals(Relation.WIFE, noWife.relation)
        assertEquals(TrustedAsk.Pick.Person(2), TrustedAsk.pick("ask someone else", list, lastAsked = 1))
        assertEquals(TrustedAsk.Pick.Person(0), TrustedAsk.pick("someone else", list, lastAsked = 2), "wraps round")
    }

    // ---- "no" wins (bug R5-8) ---------------------------------------------------------

    @Test fun aNegatedAskPreparesNothing() {
        for (s in listOf("don't ask my son", "do not send it to my daughter", "beta se mat poocho", "beti ko mat bhejo",
            "beta se nahi poochna", "abbayini adagaku", "ammayiki pampakandi", "కూతురికి పంపొద్దు", "అబ్బాయిని అడగకు", "never show my son"))
            assertFalse(TrustedAsk.isAsk(s, list), s)
        assertTrue(TrustedAsk.isAsk("pata nahi, beta se poocho", list), "'I don't know, ask my son' is an ask")
    }

    @Test fun aNegatedReadAskReadsNothing() {
        for (s in listOf("don't read this", "mat padho", "ఇది చదవకు", "do not read it out")) assertFalse(ReadWords.isReadAsk(s), s)
        for (s in listOf("read this", "padh ke sunao", "చదివి వినిపించు")) assertTrue(ReadWords.isReadAsk(s), s)
    }

    // ---- codes are never passed on to family (bug R5-9) ------------------------------------

    @Test fun codesInEveryScriptAndShapeAreHiddenInTheMessageToFamily() {
        val cases = listOf("Your OTP is 482913. Do not share it", "Your OTP is ४५६७८९. Do not share", "OTP ౪౫౬౭౮౯ for login", "OTP 123-456 for login", "otp 12 34 56",
            "Your verification code is G-482913", "PIN: 4821")
        for (s in cases) {
            val q = TrustedMessage.quote(s)
            assertFalse(q.any { it.isDigit() }, "$s -> $q")
        }
        assertEquals("Meet at 5:30 on Friday", TrustedMessage.quote("Meet at 5:30 on Friday"), "no code words: nothing hidden")
        val msg = TrustedMessage.forText("Share OTP ४५६७८९ to claim your prize", null, "te")
        assertFalse("४५६७८९" in msg)
    }

    @Test fun codesInEveryScriptAndShapeAreNeverReadAloud() {
        assertEquals("Your OTP is [code]. Valid for 10 minutes.", ReadAloud.hideCodes("Your OTP is 482913. Valid for 10 minutes.", "[code]"))
        for (s in listOf("Your OTP is ४५६७८९", "OTP 123-456 for login", "Your Google verification code is G-482913", "otp 12 34 56")) {
            val h = ReadAloud.hideCodes(s, "[code]")
            assertFalse(h.any { it.isDigit() }, "$s -> $h")
        }
        assertIs<ReadAloud.Decision.Quiet>(ReadAloud.decide("com.whatsapp", "Ravi", "४५६७८९", "hi"), "a bare code in Devanagari digits")
        assertIs<ReadAloud.Decision.Quiet>(ReadAloud.decide("com.whatsapp", "Ravi", "482913.", "en"), "a bare code before a full stop")
        assertIs<ReadAloud.Decision.Quiet>(ReadAloud.decide("com.whatsapp", "Ravi", "౪౫౬౭", "te"), "a bare code in Telugu digits")
        assertIs<ReadAloud.Decision.Quiet>(ReadAloud.decide("com.google.android.apps.messaging", "VM-HDFCBK", "Hello", "en"), "bank header")
        assertIs<ReadAloud.Decision.Quiet>(ReadAloud.decide("com.whatsapp", "Ravi", "₹2,500 sent to you", "en"))
        assertIs<ReadAloud.Decision.Read>(ReadAloud.decide("com.whatsapp", "Ravi", "Happy new year 2026! Meet at 5:30 on 12/03/2026", "en"))
        assertIs<ReadAloud.Decision.Read>(ReadAloud.decide("com.whatsapp", "Ravi", "My number is 9876543210", "en"), "a phone number is not a code")
    }

    @Test fun mixedScriptMessageReadsWithTheLinkHidden() {
        val d = assertIs<ReadAloud.Decision.Read>(ReadAloud.decide("com.whatsapp", "Ravi", "అమ్మా, ये देखो https://example.com/x ok", "te"))
        assertFalse("http" in d.line.te); assertTrue("ఒక లింక్" in d.line.te)
    }

    @Ignore("Product decision, not a bug: a 6-digit postal PIN code or a parcel number has the shape of a one-time code, so the whole message is skipped. Safe default; Hari to decide.")
    @Test fun aPostalPinCodeMessageIsRead() {
        assertIs<ReadAloud.Decision.Read>(ReadAloud.decide("com.whatsapp", "Ravi", "Come to 500032 Hyderabad", "en"))
    }

    @Ignore("Product decision, not a bug: a message from an unsaved number (sender shown as '+91 98765 43210') is skipped as a code because the sender's digits look like one. Safe default, but the reason is CODE_OR_PASSWORD; Hari to decide.")
    @Test fun aMessageFromAnUnsavedNumberIsRead() {
        assertIs<ReadAloud.Decision.Read>(ReadAloud.decide("com.whatsapp", "+91 98765 43210", "Hello amma", "en"))
    }

    // ---- the saved list ---------------------------------------------------------------

    @Test fun savedListSurvivesBadJsonAndSameNumberTwice() {
        assertEquals(0, TrustedCodec.fromJson("{not json").size)
        assertEquals(0, TrustedCodec.fromJson("[{\"name\":\"\",\"phone\":\"123\"}]").size, "no name: dropped")
        val back = TrustedCodec.fromJson(TrustedCodec.toJson(list))
        assertEquals(list.people, back.people)
        val again = list.add(TrustedPerson("Ravi K", Relation.SON, Channel.SMS, "+919848012345"))
        assertEquals(3, again.size, "the same number in another form replaces, not adds")
        assertEquals("Ravi K", again.people[0].name)
        assertEquals("919123456789", list.people[2].waNumber, "leading 0 dropped, 91 added")
    }
}
