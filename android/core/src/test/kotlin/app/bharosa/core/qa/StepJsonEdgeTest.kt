package app.bharosa.core.qa

import app.bharosa.core.Stage
import app.bharosa.core.Step
import app.bharosa.core.flow.MeterSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tester: files/steps.jsonl lines with emoji, quotes, backslashes and every control character. */
class StepJsonEdgeTest {

    /** Minimal JSON string decoder (RFC 8259 escapes), to prove the encoder round-trips. */
    private fun decode(json: String): String {
        require(json.first() == '"' && json.last() == '"') { "not a JSON string: $json" }
        val sb = StringBuilder(); var i = 1
        while (i < json.length - 1) {
            val c = json[i]
            require(c.code >= 0x20) { "raw control char ${c.code} in output" }
            require(c != '"') { "unescaped quote at $i in $json" }
            if (c != '\\') { sb.append(c); i++; continue }
            when (val e = json[i + 1]) {
                '"' -> sb.append('"'); '\\' -> sb.append('\\'); '/' -> sb.append('/')
                'b' -> sb.append('\b'); 'f' -> sb.append('\u000C'); 'n' -> sb.append('\n')
                'r' -> sb.append('\r'); 't' -> sb.append('\t')
                'u' -> { sb.append(json.substring(i + 2, i + 6).toInt(16).toChar()); i += 4 }
                else -> error("bad escape \\$e")
            }
            i += 2
        }
        return sb.toString()
    }

    @Test fun emojiQuotesAndBackslashesRoundTrip() {
        val samples = listOf(
            "Heard (typed): \"👍 ok 🙏🏽\"",
            "path C:\\Users\\hari\\steps.jsonl",
            "ఫోన్ \"మోగట్లేదు\" 📵 — हाँ ✅",
            "tab\there\r\nnew line",
            "👨‍👩‍👧 family (ZWJ sequence)",
            "",
            "\"\"\"",
            "\\\"",
            (0 until 0x20).map { it.toChar() }.joinToString(""),
        )
        for (s in samples) assertEquals(s, decode(Step.jsonString(s)), s)
    }

    @Test fun lineIsOneLineAndHasEveryField() {
        val line = Step(1_766_000_000_000L, Stage.HEARD, "say \"हाँ\" 👍\nthen go", ms = 12.345, lang = "hi-IN").toJsonLine()
        assertFalse(line.contains('\n')); assertFalse(line.contains('\r'))
        assertTrue(line.startsWith("{\"t\":1766000000000,\"stage\":\"HEARD\",\"text\":"))
        assertTrue(line.endsWith(",\"ms\":12.3,\"lang\":\"hi-IN\",\"cloudCalls\":0}"), line)
        val text = line.substringAfter("\"text\":").substringBefore(",\"ms\"")
        assertEquals("say \"हाँ\" 👍\nthen go", decode(text))
    }

    @Test fun cloudCallsIsWhatTheLineCarries() {
        // 0 only when no network call was made (the default); S6-1: a real count otherwise.
        for (st in Stage.entries) assertTrue(Step(0, st, "x").toJsonLine().endsWith("\"cloudCalls\":0}"))
        for (st in Stage.entries) assertTrue(Step(0, st, "x", cloudCalls = 7).toJsonLine().endsWith("\"cloudCalls\":7}"))
        val line = Step(1, Stage.HEARD, "x", ms = 1.0, lang = "te-IN", cloudCalls = 12).toJsonLine()
        assertTrue(line.endsWith(",\"ms\":1.0,\"lang\":\"te-IN\",\"cloudCalls\":12}"), line)
        val m = MeterSample(0, 1, "SET_\"ALARM\"", "DONE", 1.0, null, null, null, null, null, null).toJsonLine()
        assertTrue(m.contains("\"recipe\":\"SET_\\\"ALARM\\\"\"")); assertTrue(m.endsWith("\"cloudCalls\":0}"))
        val m1 = MeterSample(0, 1, "TORCH_ON", "DONE", 1.0, null, null, null, null, null, null, cloudCalls = 1).toJsonLine()
        assertTrue(m1.endsWith("\"cloudCalls\":1}"), m1)
    }

    @Test fun msUsesADotInEveryLocale() {
        val saved = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            assertTrue(Step(0, Stage.FIX, "x", ms = 1.25).toJsonLine().contains("\"ms\":1.3"))
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("hi-IN-u-nu-deva"))
            assertTrue(Step(0, Stage.FIX, "x", ms = 1.25).toJsonLine().contains("\"ms\":1.3"))
        } finally { java.util.Locale.setDefault(saved) }
    }
}
