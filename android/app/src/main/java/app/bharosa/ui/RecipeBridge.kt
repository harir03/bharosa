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
import app.bharosa.core.flow.VerifyPolicy
import app.bharosa.core.flow.Words

fun Say.words() = Words(en, hi, te)
fun Check.found() = Found(fault, readout, say.words())
fun Outcome.did() = Did(done, readout, say.words(), opened)

/**
 * The flow's detect, fix, verify and undo, over Recipes.all. A RecipeId with
 * no recipe throws, and the flow reports that as an ERROR step without
 * changing anything (today every RecipeId has one; VerifyPolicyTest checks).
 */
class RecipeBridge(private val ctx: Context, private val recipes: Map<RecipeId, Recipe> = Recipes.all) {

    private fun recipe(id: RecipeId): Recipe =
        recipes[id] ?: throw IllegalStateException("no recipe for $id in this build")

    /** A missing recipe counts as needing a yes, so nothing unknown runs unasked. */
    fun needsYes(id: RecipeId): Boolean = recipes[id]?.needsYes ?: true

    fun detect(id: RecipeId, slots: Map<String, String>): Found = recipe(id).detect(ctx, slots).found()

    fun fix(id: RecipeId, slots: Map<String, String>): Did = recipe(id).fix(ctx, slots).did()

    /**
     * Every Fix recipe, and the Do recipes that override verify (SET_ALARM,
     * CALENDAR_ADD; list in core VerifyPolicy, checked against Recipes.kt by
     * VerifyPolicyTest), read back through Recipe.verify. TORCH_ON, VOLUME_UP
     * and NAVIGATE get null ("no read-back"): their verify is the default
     * detect, which always reports the task as still to do, so it would read
     * as a FAIL.
     */
    fun verify(id: RecipeId, slots: Map<String, String>): Found? =
        if (VerifyPolicy.hasVerify(id)) recipe(id).verify(ctx, slots).found() else null

    /** The clock app sets an alarm after ACTION_SET_ALARM returns; wait this long before reading it back. */
    fun verifyDelayMs(id: RecipeId): Long = VerifyPolicy.delayMs(id)

    /** Recipe.undo; null when the recipe cannot undo (DATA_SAVER, CALENDAR_ADD, NAVIGATE). */
    fun undo(id: RecipeId): Did? = recipe(id).undo(ctx)?.did()
}
