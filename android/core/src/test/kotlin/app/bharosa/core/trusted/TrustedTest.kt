package app.bharosa.core.trusted

import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.ScamCheck
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrustedTest {
    private val ravi = TrustedPerson("Ravi", Relation.SON, Channel.WHATSAPP, "98490 12345")
    private val latha = TrustedPerson("Latha", Relation.DAUGHTER, Channel.SMS, "+91 99887 66554")
    private val mohan = TrustedPerson("Mohan Rao", Relation.FRIEND, Channel.WHATSAPP, "040-2345 6789")
    private val list = TrustedList().add(ravi).add(latha).add(mohan)

    @Test fun numbersForWhatsAppAndSms() {
        assertEquals("919849012345", ravi.waNumber)
        assertEquals("919988766554", latha.waNumber)
        assertEquals("+919988766554", latha.digits)
        assertEquals("919849012345", ravi.copy(phone = "09849012345").waNumber)
        assertEquals("447700900123", ravi.copy(phone = "0044 7700 900123").waNumber)
    }

    @Test fun addRemoveReorder() {
        assertEquals(listOf("Ravi", "Latha", "Mohan Rao"), list.people.map { it.name })
        val same = list.add(ravi.copy(name = "Ravi Kumar", phone = "+91 98490 12345"))
        assertEquals(3, same.size, "the same number replaces, not adds")
        assertEquals("Ravi Kumar", same.people[0].name)
        assertEquals(listOf("Latha", "Ravi", "Mohan Rao"), list.down(0).people.map { it.name })
        assertEquals(listOf("Mohan Rao", "Ravi", "Latha"), list.move(2, 0).people.map { it.name })
        assertEquals(listOf("Ravi", "Mohan Rao"), list.remove(1).people.map { it.name })
        assertEquals(list.people, list.up(0).people, "the first can't go higher")
        assertEquals(list.people, list.remove(9).people)
        var big = TrustedList()
        for (i in 0 until 15) big = big.add(TrustedPerson("P$i", Relation.OTHER, Channel.SMS, "98765432${10 + i}"))
        assertEquals(TrustedList.MAX, big.size)
    }

    @Test fun aPickedContactIsFoundOnlyWhenOnTheList() {
        // Review, 20 Dec: on a full list the picked contact is not added; asking "index 0" sent the message to Ravi.
        assertEquals(1, list.indexOf(latha))
        assertEquals(0, list.indexOf(ravi.copy(phone = "+91 98490 12345")), "the same number in another form")
        var full = TrustedList()
        for (i in 0 until TrustedList.MAX) full = full.add(TrustedPerson("P$i", Relation.OTHER, Channel.SMS, "98765432${10 + i}"))
        val nobody = TrustedPerson("New", Relation.SON, Channel.SMS, "91234 56789")
        assertEquals(-1, full.add(nobody).indexOf(nobody))
    }

    @Test fun someoneElseWrapsRound() {
        assertEquals(1, list.after(0))
        assertEquals(0, list.after(2))
        assertEquals(0, list.after(-1))
        assertNull(TrustedList().add(ravi).after(0))
        assertNull(TrustedList().after(0))
    }

    @Test fun savedAndReadBack() {
        val json = TrustedCodec.toJson(list)
        assertEquals(list.people, TrustedCodec.fromJson(json).people)
        val quoted = TrustedList().add(TrustedPerson("A \"B\" \\ C", Relation.OTHER, Channel.SMS, "9876543210"))
        assertEquals(quoted.people, TrustedCodec.fromJson(TrustedCodec.toJson(quoted)).people)
        assertTrue(TrustedCodec.fromJson("garbage").isEmpty())
        assertTrue(TrustedCodec.fromJson(null).isEmpty())
        val partly = TrustedCodec.fromJson("[{\"name\":\"X\",\"phone\":\"9876543210\",\"relation\":\"UNCLE\"},{\"name\":\"\",\"phone\":\"1\"},5]")
        assertEquals(1, partly.size)
        assertEquals(Relation.OTHER, partly.first()!!.relation)
        assertEquals(Channel.WHATSAPP, partly.first()!!.channel)
    }

    @Test fun relationFromContactNameOrSentence() {
        assertEquals(Relation.SON, Relation.inText("Ravi Son"))
        assertEquals(Relation.SON, Relation.inText("Beta"))
        assertEquals(Relation.DAUGHTER, Relation.inText("బేబీ అమ్మాయి"))
        assertEquals(Relation.SON, Relation.inText("మా అబ్బాయిని అడుగు"), "Telugu ending on the stem")
        assertEquals(Relation.DAUGHTER, Relation.inText("बेटी से पूछो"))
        assertEquals(Relation.FRIEND, Relation.inText("my friend"))
        assertNull(Relation.inText("Suresh Kumar"))
    }

    @Test fun voicePicksThePerson() {
        fun pick(s: String, last: Int? = null) = TrustedAsk.pick(s, list, last)
        assertEquals(TrustedAsk.Pick.Person(0), pick("ask my son"))
        assertEquals(TrustedAsk.Pick.Person(0), pick("beta se poocho"))
        assertEquals(TrustedAsk.Pick.Person(0), pick("maa abbayini adugu"))
        assertEquals(TrustedAsk.Pick.Person(0), pick("మా అబ్బాయిని అడుగు"))
        assertEquals(TrustedAsk.Pick.Person(1), pick("ask my daughter"))
        assertEquals(TrustedAsk.Pick.Person(1), pick("बेटी से पूछो"))
        assertEquals(TrustedAsk.Pick.Person(2), pick("ask Mohan"))
        assertEquals(TrustedAsk.Pick.Person(2), pick("dost se poocho"))
        assertEquals(TrustedAsk.Pick.Person(1), pick("ask someone else", last = 0))
        assertEquals(TrustedAsk.Pick.Person(0), pick("kisi aur se poocho", last = 2))
        assertEquals(TrustedAsk.Pick.Person(0), pick("ask my family"))
        assertEquals(TrustedAsk.Pick.NoOneWith(Relation.WIFE), pick("ask my wife"))
        assertEquals(TrustedAsk.Pick.NobodySaved, TrustedAsk.pick("ask my son", TrustedList()))
        assertEquals(TrustedAsk.Pick.SomeoneElse, TrustedAsk.pick("ask someone else", TrustedList().add(ravi), 0))
    }

    @Test fun isAskNeedsAnAskWordAndSomeone() {
        for (s in listOf("ask my son", "beta se poocho", "maa abbayini adugu", "ask Mohan", "ask someone else", "kisi aur se poocho",
                "అమ్మాయిని అడగండి", "send it to my daughter"))
            assertTrue(TrustedAsk.isAsk(s, list), s)
        for (s in listOf("is this a scam", "turn on the torch", "my son is coming", "ask", "Ravi"))
            assertFalse(TrustedAsk.isAsk(s, list), s)
    }

    @Test fun textMessageInThreeLanguagesQuotesAndHidesCodes() {
        val msg = "Your KYC is blocked. Share OTP 482913 now to avoid account closure. Call 9876543210"
        val r = ScamCheck.check(msg)
        val en = TrustedMessage.forText(msg, r, "en-IN", "Amma")
        assertTrue(en.startsWith("Amma got this message. Bharosa thinks it may be a scam. Is it real? Please reply Safe or Scam."), en)
        assertFalse("482913" in en, "a code is never passed on")
        assertTrue("••••" in en)
        assertTrue("9876543210" in en, "a ten-digit phone number is kept")
        assertTrue(TrustedMessage.forText(msg, r, "en", null).startsWith("I got this message."))
        val hi = TrustedMessage.forText(msg, r, "hi-IN")
        val te = TrustedMessage.forText(msg, r, "te-IN")
        assertTrue("धोखा" in hi && "\"" in hi)
        assertTrue("మోసం" in te)
        assertFalse("482913" in hi || "482913" in te)
    }

    @Test fun messageWithoutCodeWordsKeepsNumbers() {
        assertEquals("Meet at 1030 near gate 4521", TrustedMessage.quote("Meet  at 1030\nnear gate 4521"))
        val long = "a".repeat(TrustedMessage.MAX_QUOTE + 50)
        assertEquals(TrustedMessage.MAX_QUOTE + 1, TrustedMessage.quote(long).length)
    }

    @Test fun photoVariant() {
        val ai = AiCheck.Result(AiCheck.Verdict.NO_LABEL, null, emptyList())
        val en = TrustedMessage.forPhoto(ai, "en")
        assertTrue("Is this photo real or made by AI?" in en)
        assertTrue("no AI label" in en)
        assertTrue("separately" in TrustedMessage.forPhoto(ai, "en", photoAttached = false))
        assertTrue("AI" in TrustedMessage.forPhoto(ai, "hi") && "AI" in TrustedMessage.forPhoto(ai, "te"))
    }

    @Test fun linesForTheLogAndSpeechNeverHoldTheMessage() {
        val line = TrustedMessage.logLine(ravi, photo = false, channel = Channel.WHATSAPP)
        assertTrue(line.startsWith("Trusted: prepared a WhatsApp message to son (Ravi)"))
        for (l in listOf("en", "hi", "te")) {
            assertTrue("Ravi" in TrustedMessage.ready(ravi, l))
            assertTrue(TrustedMessage.nobody(l).isNotBlank())
            assertTrue(TrustedMessage.noOneWith(Relation.WIFE, l).isNotBlank())
        }
        assertEquals("Ravi (son)", ravi.label("en"))
        assertEquals("Ravi (అబ్బాయి)", ravi.label("te"))
    }
}
