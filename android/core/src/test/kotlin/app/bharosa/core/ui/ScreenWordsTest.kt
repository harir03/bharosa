package app.bharosa.core.ui

import app.bharosa.core.flow.Words
import kotlin.test.Test
import kotlin.test.assertTrue

class ScreenWordsTest {
    private fun all(): Map<String, Words> = ScreenWords::class.java.declaredFields
        .filter { it.type == Words::class.java }
        .onEach { it.isAccessible = true }
        .associate { it.name to it.get(ScreenWords) as Words }

    @Test fun everyLineHasThreeLanguages() {
        val words = all()
        assertTrue(words.size > 60, "found ${words.size}")
        for ((name, w) in words) {
            assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank(), name)
            // Hindi in Devanagari and Telugu in Telugu script, unless the line is a name or a code.
            assertTrue(w.hi.any { it in '\u0900'..'\u097F' } || w.hi == w.en, "$name hi")
            assertTrue(w.te.any { it in '\u0C00'..'\u0C7F' } || w.te == w.en, "$name te")
        }
    }

    @Test fun placeholdersMatchAcrossLanguages() {
        for ((name, w) in all()) {
            val marks = listOf("%s", "%1\$d", "%2\$d")
            for (m in marks) assertTrue((m in w.en) == (m in w.hi) && (m in w.en) == (m in w.te), "$name $m")
        }
        assertTrue(ScreenWords.STEP_OF.get("hi-IN").format(2, 5).contains("2"))
    }

    @Test fun neverSaysSafe() {
        for ((name, w) in all()) assertTrue(!Regex("\\bsafe\\b", RegexOption.IGNORE_CASE).containsMatchIn(w.en) || name == "CLOUD_AI_WHY", name)
    }
}
