package app.bharosa.core.qa

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.RecipeId.*
import app.bharosa.core.flow.UndoWords
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Tester: the Maestro flows in tools/test/maestro cannot run here (no device),
 * but two things about them can: every typed request picks the recipe the
 * flow is about, and every caption a flow waits for is a line the code can
 * actually say (a string literal in core or app, with templates as wildcards).
 */
class MaestroFlowTextTest {
    private fun dir(rel: String) = listOf(File("../../$rel"), File("../$rel"), File(rel)).firstOrNull { it.isDirectory }
        ?: fail("$rel not found from ${File(".").absolutePath}")

    private val flows by lazy { dir("tools/test/maestro").listFiles()!!.filter { it.name.endsWith(".yaml") && !it.name.startsWith("_") } }

    private val expected: Map<String, List<List<RecipeId>>> = mapOf(
        "fix_calls_dnd.yaml" to listOf(listOf(CALLS_SILENT)),
        "fix_calls_silent_mode.yaml" to listOf(listOf(CALLS_SILENT)),
        "fix_data_saver.yaml" to listOf(listOf(DATA_SAVER)),
        "fix_whatsapp_notifications.yaml" to listOf(listOf(APP_NOTIFICATIONS)),
        "fix_text_too_small.yaml" to listOf(listOf(TEXT_TOO_SMALL)),
        "fix_screen_dim.yaml" to listOf(listOf(SCREEN_DIM)),
        "do_daily_alarm.yaml" to listOf(listOf(SET_ALARM)),
        "do_calendar_friday.yaml" to listOf(listOf(CALENDAR_ADD)),
        "do_route_hospital.yaml" to listOf(listOf(NAVIGATE)),
        "do_torch.yaml" to listOf(listOf(TORCH_ON)),
        "do_volume.yaml" to listOf(listOf(VOLUME_UP)),
        "compound_slide9.yaml" to listOf(listOf(SET_ALARM, CALENDAR_ADD), listOf(SET_ALARM, CALENDAR_ADD)),
        "refusal_no.yaml" to listOf(listOf(CALLS_SILENT)),
        "unclear_request.yaml" to listOf(emptyList()),
        // "undo" picks no recipe: it is caught by UndoWords before the matcher (see typedUndoIsASpokenUndo).
        "undo_spoken.yaml" to listOf(listOf(CALLS_SILENT), emptyList(), emptyList()),
        "undo_button.yaml" to listOf(listOf(CALLS_SILENT)),
    )

    private val ANSWERS = setOf("10 in the morning")

    private val allFlows by lazy { dir("tools/test/maestro").listFiles()!!.filter { it.name.endsWith(".yaml") } }

    private fun values(f: File, key: String) = f.readLines().map { it.trim() }
        .filter { it.startsWith("- $key: \"") }.map { it.substringAfter("\"").substringBeforeLast("\"") }

    /** YAML "\\?" is the regex \? ; Maestro then matches a literal ?. */
    private fun literal(yaml: String) = yaml.replace(Regex("\\\\\\\\(.)"), "$1")

    @Test fun everyFlowIsKnownAndSaysItIsNotRunHere() {
        assertEquals(expected.keys, flows.map { it.name }.toSet())
        for (f in flows) assertTrue(f.readText().startsWith("# NOT RUN HERE: NO DEVICE."), f.name)
    }

    @Test fun typedRequestsPickTheFlowsRecipe() {
        for (f in flows) {
            // Answers typed to "What time on Friday?" are not requests (MainActivity.go delivers them as the answer).
            val typed = values(f, "inputText").filter { it !in ANSWERS }
            val want = expected.getValue(f.name)
            assertEquals(want.size, typed.size, "${f.name}: inputText count")
            for ((t, w) in typed.zip(want)) assertEquals(w, Matcher.matchAll(t).map { it.recipe }, "${f.name}: '$t'")
        }
    }

    /** Every string literal in core and app of 9+ characters, templates as wildcards. */
    private val codeLines: List<Regex> by lazy {
        val src = listOf(dir("android/core/src/main"), dir("android/app/src/main")).flatMap { d -> d.walk().filter { it.extension == "kt" }.toList() }
            .joinToString("\n") { it.readText() }
        Regex("\"((?:[^\"\\\\\\n]|\\\\.)*)\"").findAll(src).map { it.groupValues[1] }
            .filter { it.length > 8 }
            .map { lit ->
                // template parts become wildcards; escapes in the Kotlin literal are read back
                val parts = lit.split(Regex("\\$\\{[^}]*\\}|\\$[A-Za-z_][A-Za-z0-9_.]*"))
                Regex(parts.joinToString(".*") { Regex.escape(it.replace("\\'", "'").replace("\\\"", "\"")) })
            }.toList()
    }

    @Test fun typedUndoIsASpokenUndo() {
        val typed = values(flows.first { it.name == "undo_spoken.yaml" }, "inputText").filter { it == "undo" }
        assertEquals(2, typed.size)
        for (t in typed) assertTrue(UndoWords.isUndo(t), t)
    }

    /**
     * A wait with a regex in it (".*") was skipped by the caption check, which is how
     * "Cloud calls: 0.*" outlived the header change. Its literal start must be in the code.
     */
    @Test fun everyRegexCaptionStartsWithTextTheCodeHas() {
        for (f in allFlows) for (a in values(f, "assertVisible") + values(f, "assertNotVisible")) {
            if (!a.contains(".*") && !a.contains("|")) continue
            val head = literal(a.substringBefore(".*").substringBefore("|"))
            if (head.length < 8) continue
            // head may stop inside a code line (hitEnd: the text ran out while still matching). A code line
            // that starts with a template (".*") would match anything, so it does not count here.
            assertTrue(codeLines.any { !it.pattern.startsWith("\\Q\\E") && it.toPattern().matcher(head).let { m -> m.matches() || m.hitEnd() } }, "${f.name}: no code line starts \"$head\"")
        }
        for (f in allFlows) assertTrue("Cloud calls" !in f.readText(), "${f.name} still waits for the old header")
    }

    @Test fun everyAwaitedCaptionIsALineTheCodeCanSay() {
        for (f in allFlows) for (a in values(f, "assertVisible")) {
            if (a.contains(".*") || a.contains("|")) continue   // regex checks; covered by the recipe test
            val text = literal(a)
            assertTrue(codeLines.any { it.matches(text) }, "${f.name}: no code line can say \"$text\"")
        }
    }
}
