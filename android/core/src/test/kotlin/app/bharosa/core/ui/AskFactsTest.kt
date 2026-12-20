package app.bharosa.core.ui

import app.bharosa.core.RecipeId
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

class AskFactsTest {
    /** Each `object X : Recipe {` block of Recipes.kt, by its RecipeId, and whether it overrides undo. */
    private fun undoByRecipe(): Map<RecipeId, Boolean> {
        val rel = "app/src/main/java/app/bharosa/Recipes.kt"
        val src = listOf(File("../$rel"), File(rel)).firstOrNull { it.isFile }?.readText() ?: fail("$rel not found")
        val blocks = Regex("\\nobject \\w+ : Recipe \\{").findAll(src).map { it.range.first }.toList() + src.length
        return blocks.zipWithNext().associate { (a, b) ->
            val body = src.substring(a, b)
            val id = Regex("override val id = RecipeId\\.(\\w+)").find(body)?.groupValues?.get(1) ?: fail("no id in $body")
            RecipeId.valueOf(id) to body.contains("override fun undo(")
        }
    }

    @Test fun noUndoMatchesRecipes() {
        val m = undoByRecipe()
        assertEquals(RecipeId.entries.toSet(), m.keys)
        assertEquals(m.filterValues { !it }.keys, AskFacts.NO_UNDO)
    }
}
