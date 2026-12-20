package app.bharosa.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Runs every row of tests/requests.csv through the ladder (keywords only
 * today) and prints the pass rate per language and overall.
 *
 * Threshold: the build fails if the overall pass rate is below 90% or any
 * one language is below 80%. The rows were written by the same builder who
 * wrote the word lists, so this rate is optimistic; quote it only as "on our
 * own 92 requests", not as accuracy on real elders.
 */
class RequestsCsvTest {

    data class Row(val id: String, val lang: String, val text: String, val recipe: String, val slots: String)

    private fun csvFile(): File {
        // Gradle runs tests with the project dir (android/core) as working dir.
        val candidates = listOf(File("../../tests/requests.csv"), File("tests/requests.csv"), File("../tests/requests.csv"))
        return candidates.firstOrNull { it.isFile } ?: fail("tests/requests.csv not found from ${File(".").absolutePath}")
    }

    /** RFC 4180 enough for this file: quoted fields may hold commas and "" quotes. */
    private fun parseLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var q = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                q && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                c == '"' -> q = !q
                c == ',' && !q -> { out += cur.toString(); cur.clear() }
                else -> cur.append(c)
            }
            i++
        }
        out += cur.toString()
        return out
    }

    private fun rows(): List<Row> = csvFile().readLines(Charsets.UTF_8)
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .drop(1) // header
        .map { parseLine(it) }
        .map { f -> Row(f[0], f[1], f[2], f[3], f.getOrElse(4) { "" }) }

    private fun slotMap(s: String): Map<String, String> = s.split(';').filter { it.isNotBlank() }
        .associate { kv -> kv.substringBefore('=').trim() to kv.substringAfter('=').trim() }

    /** Returns null on pass, or why it failed. */
    private fun check(ladder: Ladder, r: Row): String? {
        val expected = if (r.recipe == "NONE") emptyList() else r.recipe.split('+')
        val groups = if (r.slots.isBlank()) expected.map { emptyMap<String, String>() } else r.slots.split('|').map(::slotMap)
        // pickAll for every row, as the app does (Flow.choose): a single request must give exactly one pick.
        val picks = ladder.pickAll(r.text)
        val got = picks.map { it.recipe.name }
        if (got != expected) return "expected $expected, got $got"
        for ((i, want) in groups.withIndex()) {
            val have = picks[i].slots
            for ((k, v) in want) if (have[k] != v) return "${expected[i]} slot $k: expected '$v', got '${have[k]}' (all: $have)"
        }
        return null
    }

    @Test fun passRatePerLanguage() {
        val ladder = Ladder.keywordsOnly()
        val all = rows()
        assertTrue(all.size >= 36, "need at least 36 rows, have ${all.size}")
        val results = all.map { it to check(ladder, it) }
        val byLang = results.groupBy { it.first.lang }
        val sb = StringBuilder("\nRequests CSV pass rate (keyword rung only):\n")
        fun pct(n: Int, d: Int) = String.format(java.util.Locale.US, "%.1f%%", 100.0 * n / d)
        for ((lang, rs) in byLang.toSortedMap()) {
            val pass = rs.count { it.second == null }
            sb.append("  $lang: $pass/${rs.size} = ${pct(pass, rs.size)}\n")
        }
        val pass = results.count { it.second == null }
        sb.append("  overall: $pass/${results.size} = ${pct(pass, results.size)}\n")
        for ((r, why) in results) if (why != null) sb.append("  FAIL ${r.id} \"${r.text}\": $why\n")
        println(sb)

        val overall = pass.toDouble() / results.size
        assertTrue(overall >= 0.90, "overall pass rate below 90%:$sb")
        for ((lang, rs) in byLang) {
            val rate = rs.count { it.second == null }.toDouble() / rs.size
            assertTrue(rate >= 0.80, "$lang pass rate below 80%:$sb")
        }
    }

    @Test fun csvCoversEveryRecipeAndEachLanguage() {
        val all = rows()
        val named = all.flatMap { it.recipe.split('+') }.toSet()
        for (id in RecipeId.entries) assertTrue(id.name in named, "no row for ${id.name}")
        assertTrue("NONE" in named, "no row that must give no match")
        val counts = all.groupingBy { it.lang }.eachCount()
        for (lang in listOf("en", "hi", "te")) assertTrue((counts[lang] ?: 0) >= 10, "fewer than 10 $lang rows: $counts")
        assertTrue(all.any { it.lang == "hi" && it.id.contains("-r-") }, "no Roman Hindi row")
        assertTrue(all.any { it.lang == "te" && it.id.contains("-r-") }, "no Roman Telugu row")
    }
}
