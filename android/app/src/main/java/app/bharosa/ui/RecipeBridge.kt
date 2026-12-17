package app.bharosa.ui

import android.content.Context
import app.bharosa.Check
import app.bharosa.Outcome
import app.bharosa.Recipe
import app.bharosa.Recipes
import app.bharosa.Say
import app.bharosa.core.RecipeId
import app.bharosa.core.flow.Did
import app.bharosa.core.flow.Found
import app.bharosa.core.flow.Words

fun Say.words() = Words(en, hi, te)
fun Check.found() = Found(fault, readout, say.words())
fun Outcome.did() = Did(done, readout, say.words(), opened)

/**
 * The flow's detect, fix and verify, over Recipes.all. A RecipeId with no
 * recipe yet (CALENDAR_ADD and NAVIGATE until the recipes builder adds them)
 * throws, and the flow reports that as an ERROR step without changing anything.
 */
class RecipeBridge(private val ctx: Context, private val recipes: Map<RecipeId, Recipe> = Recipes.all) {

    private fun recipe(id: RecipeId): Recipe =
        recipes[id] ?: throw IllegalStateException("no recipe for $id in this build")

    /** A missing recipe counts as needing a yes, so nothing unknown runs unasked. */
    fun needsYes(id: RecipeId): Boolean = recipes[id]?.needsYes ?: true

    fun detect(id: RecipeId, slots: Map<String, String>): Found = recipe(id).detect(ctx, slots).found()

    fun fix(id: RecipeId, slots: Map<String, String>): Did = recipe(id).fix(ctx, slots).did()

    /**
     * Fix recipes read their setting again through Recipe.verify. Do recipes
     * get null ("no read-back"): their detect, which verify defaults to,
     * always reports the task as still to do, so it would read as a FAIL.
     * Flip this once Do recipes have a real verify (see the report).
     */
    fun verify(id: RecipeId, slots: Map<String, String>): Found? =
        if (id.kind == RecipeId.Kind.DO) null else recipe(id).verify(ctx, slots).found()
}
