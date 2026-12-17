package app.bharosa.core.flow

import app.bharosa.core.RecipeId
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * RecipeBridge uses VerifyPolicy to decide which Do recipes get a read-back.
 * This test reads app/src/main/java/app/bharosa/Recipes.kt and checks that the
 * list matches the Do recipe objects that override verify, so it cannot drift.
 */
class VerifyPolicyTest {
    private fun recipesKt(): String {
        val rel = "app/src/main/java/app/bharosa/Recipes.kt"
        val f = listOf(File("../$rel"), File(rel), File("android/$rel")).firstOrNull { it.isFile }
            ?: fail("Recipes.kt not found from ${File(".").absolutePath}")
        return f.readText()
    }

    @Test fun doRecipesWithVerifyMatchRecipesKt() {
        val src = recipesKt()
        val blocks = src.split(Regex("\n(?=object \\w+ : Recipe)")).drop(1)
        val ids = Regex("override val id = RecipeId\\.(\\w+)")
        val overriding = blocks.mapNotNull { b ->
            val id = ids.find(b)?.groupValues?.get(1) ?: return@mapNotNull null
            RecipeId.valueOf(id) to b.contains("override fun verify(")
        }
        assertEquals(RecipeId.entries.toSet(), overriding.map { it.first }.toSet(), "every RecipeId has one recipe object")
        val doWithVerify = overriding.filter { it.first.kind == RecipeId.Kind.DO && it.second }.map { it.first }.toSet()
        assertEquals(doWithVerify, VerifyPolicy.DO_WITH_VERIFY)
        val fixWithout = overriding.filter { it.first.kind == RecipeId.Kind.FIX && !it.second }.map { it.first }
        assertEquals(emptyList(), fixWithout, "every Fix recipe has its own verify")
    }

    @Test fun policy() {
        assertTrue(VerifyPolicy.hasVerify(RecipeId.CALLS_SILENT))
        assertTrue(VerifyPolicy.hasVerify(RecipeId.SET_ALARM))
        assertTrue(VerifyPolicy.hasVerify(RecipeId.CALENDAR_ADD))
        for (id in listOf(RecipeId.TORCH_ON, RecipeId.VOLUME_UP, RecipeId.NAVIGATE)) assertEquals(false, VerifyPolicy.hasVerify(id), "$id")
        assertEquals(1500L, VerifyPolicy.delayMs(RecipeId.SET_ALARM))
        assertEquals(0L, VerifyPolicy.delayMs(RecipeId.CALENDAR_ADD))
    }
}
