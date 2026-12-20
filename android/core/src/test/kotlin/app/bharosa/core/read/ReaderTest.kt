package app.bharosa.core.read

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ChunkerTest {
    @Test fun splitsAtSentenceEndsInEachScript() {
        assertEquals(listOf("One. Two! Three?"), Chunker.split("One. Two! Three?"))
        val parts = Chunker.split("First one. Second one.", max = 12)
        assertEquals(listOf("First one.", "Second one."), parts)
        assertEquals(listOf("पहला वाक्य।", "दूसरा वाक्य।"), Chunker.split("पहला वाक्य।दूसरा वाक्य।", max = 14))
        assertEquals(listOf("మొదటిది.", "రెండవది."), Chunker.split("మొదటిది. రెండవది.", max = 9))
        assertEquals(listOf("line one", "line two"), Chunker.split("line one\n\nline two", max = 9))
    }

    @Test fun packsUpToMaxAndCutsLongSentencesAtCommasOrSpaces() {
        val text = (1..60).joinToString(" ") { "Sentence number $it is here." }
        val parts = Chunker.split(text)
        assertTrue(parts.all { it.length <= Chunker.MAX }, parts.map { it.length }.toString())
        assertTrue(parts.size in 5..8)
        assertEquals(text, parts.joinToString(" "))
        val long = (1..100).joinToString(", ") { "item $it" }
        val cut = Chunker.split(long)
        assertTrue(cut.all { it.length <= Chunker.MAX })
        assertTrue(cut.dropLast(1).all { it.endsWith(",") }, "cut after a comma")
        val noSpaces = "x".repeat(900)
        assertEquals(listOf(400, 400, 100), Chunker.split(noSpaces).map { it.length })
    }

    @Test fun emptyAndHuge() {
        assertTrue(Chunker.split("   \n ").isEmpty())
        assertTrue(Chunker.split("a. ".repeat(20_000)).joinToString(" ").length <= Chunker.LIMIT)
    }
}

class ReaderStateTest {
    private val text = "Part one is here. Part two is here. Part three is here."
    private fun reader() = ReaderState(text, max = 20)

    @Test fun playsEachPartInTurnAndEnds() {
        val r = reader()
        assertEquals(3, r.parts.size)
        val a = r.play() as ReaderState.Do.Speak
        assertEquals("Part one is here.", a.text)
        assertEquals(1.0f, a.rate)
        assertEquals(0 to 3, a.position to a.of)
        val b = r.done(a.ticket) as ReaderState.Do.Speak
        assertEquals("Part two is here.", b.text)
        val c = r.done(b.ticket) as ReaderState.Do.Speak
        assertIs<ReaderState.Do.Finished>(r.done(c.ticket))
        assertFalse(r.playing)
        assertEquals(0, r.position, "ready to hear again from the start")
    }

    @Test fun staleDoneIsIgnored() {
        val r = reader()
        val a = r.play() as ReaderState.Do.Speak
        val b = r.next() as ReaderState.Do.Speak
        assertEquals("Part two is here.", b.text)
        assertIs<ReaderState.Do.Nothing>(r.done(a.ticket), "the cut-off part's done must not skip ahead")
        assertEquals(1, r.position)
    }

    @Test fun pauseKeepsThePlaceAndPlayResumesThatPart() {
        val r = reader()
        val a = r.play() as ReaderState.Do.Speak
        r.done(a.ticket)
        assertIs<ReaderState.Do.Silence>(r.pause())
        assertIs<ReaderState.Do.Nothing>(r.pause())
        assertEquals(1, r.position)
        assertEquals("Part two is here.", (r.toggle() as ReaderState.Do.Speak).text)
        assertIs<ReaderState.Do.Silence>(r.stop())
    }

    @Test fun backAndNextWhilePausedOnlyMove() {
        val r = reader()
        assertIs<ReaderState.Do.Nothing>(r.next())
        assertEquals(1, r.position)
        r.next()
        assertIs<ReaderState.Do.Nothing>(r.next(), "no part after the last")
        assertEquals(2, r.position)
        r.back(); r.back(); r.back()
        assertEquals(0, r.position)
        assertEquals("Part one is here.", (r.play() as ReaderState.Do.Speak).text)
    }

    @Test fun fourSpeeds() {
        val r = reader()
        assertEquals(listOf(0.75f, 1.0f, 1.25f, 1.5f), ReaderState.RATES.toList())
        r.slower(); assertEquals(0.75f, r.rate)
        assertIs<ReaderState.Do.Nothing>(r.slower())
        r.play()
        val f = r.faster() as ReaderState.Do.Speak
        assertEquals(1.0f, f.rate, "a new speed starts the part again")
        r.faster(); r.faster(); r.faster()
        assertEquals(1.5f, r.rate)
    }

    @Test fun failedSpeechStops() {
        val r = reader()
        val a = r.play() as ReaderState.Do.Speak
        assertIs<ReaderState.Do.Silence>(r.done(a.ticket, failed = true))
        assertFalse(r.playing)
    }

    @Test fun emptyReaderDoesNothing() {
        val r = ReaderState("  ")
        assertTrue(r.isEmpty)
        assertIs<ReaderState.Do.Nothing>(r.play())
        assertIs<ReaderState.Do.Nothing>(r.back())
    }
}

class ReadWordsTest {
    @Test fun readAsks() {
        for (s in listOf("read this", "please read it to me", "padh ke sunao", "पढ़कर सुनाओ", "chadivi vinipinchu", "చదివి వినిపించండి", "Read aloud"))
            assertTrue(ReadWords.isReadAsk(s), s)
        for (s in listOf("gana sunao", "is this a scam", "my son's studies are fine and he will read this later today ok"))
            assertFalse(ReadWords.isReadAsk(s), s)
    }
}
