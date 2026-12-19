package app.bharosa.core.qa

import app.bharosa.core.RecipeId
import app.bharosa.core.Rung
import app.bharosa.core.Stage
import app.bharosa.core.fix.Risk
import app.bharosa.core.flow.Ending
import app.bharosa.core.flow.Flow
import app.bharosa.core.flow.Reply
import app.bharosa.core.Confirm
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Tester: every recipe is reachable from the big-button list (ladder rung 4),
 * and every Fix waits for a yes. The labels live in the app module
 * (app/.../Recipes.kt), which cannot run here, so that part is a source check.
 */
class ButtonsAndRiskTest {

    private fun appFile(rel: String): File {
        val f = listOf(File("../app/src/main/java/app/bharosa/$rel"), File("app/src/main/java/app/bharosa/$rel"))
            .firstOrNull { it.isFile } ?: fail("app source $rel not found from ${File(".").absolutePath}")
        return f
    }

    @Test fun everyRecipeHasABigButtonLabelAndARecipe() {
        val src = appFile("Recipes.kt").readText()
        val labels = src.substringAfter("val labels").substringBefore("\n    )\n")
        for (id in RecipeId.entries) {
            assertTrue(Regex("RecipeId\\.${id.name} to Say\\(").containsMatchIn(labels), "no big-button label for $id")
            assertTrue(Regex("override val id = RecipeId\\.${id.name}\\b").containsMatchIn(src), "no Recipe object for $id")
        }
        val all = src.substringAfter("val all: Map<RecipeId, Recipe> = listOf(").substringBefore(")")
        assertEquals(RecipeId.entries.size, all.split(',').map { it.trim() }.filter { it.isNotEmpty() }.size, "Recipes.all: $all")
    }

    @Test fun theScreenDrawsOneButtonPerLabelAndTapsTheFlow() {
        val src = appFile("MainActivity.kt").readText()
        assertTrue(src.contains("for ((id, label) in Recipes.labels)"), "MainActivity no longer loops Recipes.labels")
        assertTrue(src.contains("flow.tapped(id"), "big buttons no longer call flow.tapped")
    }

    @Test fun noRecipeOverridesTheYesRule() {
        for (f in listOf("Recipes.kt", "recipes/Android.kt")) {
            assertFalse(appFile(f).readText().contains("override val needsYes"), "$f overrides needsYes")
        }
    }

    @Test fun everyFixNeedsAYes() {
        for (id in RecipeId.entries.filter { it.kind == RecipeId.Kind.FIX }) assertTrue(Risk.needsYes(id), "$id")
    }

    @Test fun everyTappedRecipeRunsAndFixesOnlyAfterAYesWhereNeeded() {
        for (id in RecipeId.entries) {
            val port = QaPort()
            Flow(port) { fail("picker must not run on a tap") }.tapped(id)
            assertTrue(port.calls.contains("detect $id"), "$id: ${port.calls}")
            val picked = port.steps.first { it.stage == Stage.PICKED }.text
            assertTrue(picked.contains("rung ${Rung.BUTTONS.step}"), picked)
            if (Risk.needsYes(id)) {
                assertFalse(port.fixed, "$id fixed before a yes")
                port.answer(Reply.Tapped(Confirm.Answer.YES))
            }
            assertTrue(port.fixed, "$id never fixed: ${port.calls}")
            val want = if (id.kind == RecipeId.Kind.DO) Ending.DONE else Ending.FIXED
            assertEquals(want, port.summaries.single().ending, "$id")
        }
    }

    @Test fun noUnclearAndSilenceNeverFixAnyRecipeThatNeedsAYes() {
        val answers = listOf(Reply.Spoken("no"), Reply.Spoken("వద్దు"), Reply.Spoken("nahi"), Reply.Spoken(null),
            Reply.Spoken(""), Reply.Spoken("hmm"), Reply.Spoken("haan nahi"), Reply.Tapped(Confirm.Answer.NO),
            Reply.Tapped(Confirm.Answer.UNCLEAR))
        for (id in RecipeId.entries.filter { Risk.needsYes(it) }) for (a in answers) {
            val port = QaPort()
            Flow(port) { null }.tapped(id)
            port.answer(a)
            assertFalse(port.fixed, "$id fixed on $a")
            val e = port.summaries.single().ending
            assertTrue(e == Ending.DECLINED || e == Ending.UNCLEAR, "$id on $a ended $e")
        }
    }

    @Test fun aNewRequestWhileAskingDropsTheOldOneUnfixed() {
        val port = QaPort()
        val flow = Flow(port) { null }
        flow.tapped(RecipeId.DATA_SAVER)
        flow.tapped(RecipeId.TORCH_ON)
        assertEquals(Ending.CANCELLED, port.summaries.first().ending)
        assertTrue(port.calls.contains("stopAsking"))
        assertFalse(port.calls.contains("fix DATA_SAVER"))
        // Review B8: the torch now asks first too, and runs only on its own yes.
        assertFalse(port.calls.contains("fix TORCH_ON"))
        port.answer(Reply.Tapped(Confirm.Answer.YES))
        assertFalse(port.calls.contains("fix DATA_SAVER"))
        assertTrue(port.calls.contains("fix TORCH_ON"))
    }
}
