package app.bharosa.core.qa

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.RecipeId.*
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
    )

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
            val typed = values(f, "inputText")
            val want = expected.getValue(f.name)
            assertEquals(want.size, typed.size, "${f.name}: inputText count")
            for ((t, w) in typed.zip(want)) assertEquals(w, Matcher.matchAll(t).map { it.recipe }, "${f.name}: '$t'")
        }
    }

    @Test fun everyAwaitedCaptionIsALineTheCodeCanSay() {
        val src = listOf(dir("android/core/src/main"), dir("android/app/src/main")).flatMap { d -> d.walk().filter { it.extension == "kt" }.toList() }
            .joinToString("\n") { it.readText() }
        val lits = Regex("\"((?:[^\"\\\\\\n]|\\\\.)*)\"").findAll(src).map { it.groupValues[1] }
            .filter { it.length > 8 }
            .map { lit ->
                // template parts become wildcards; escapes in the Kotlin literal are read back
                val parts = lit.split(Regex("\\$\\{[^}]*\\}|\\$[A-Za-z_][A-Za-z0-9_.]*"))
                Regex(parts.joinToString(".*") { Regex.escape(it.replace("\\'", "'").replace("\\\"", "\"")) })
            }.toList()
        for (f in flows) for (a in values(f, "assertVisible")) {
            if (a.contains(".*") || a.contains("|")) continue   // regex checks; covered by the recipe test
            val text = literal(a)
            assertTrue(lits.any { it.matches(text) }, "${f.name}: no code line can say \"$text\"")
        }
    }
}
