package app.bharosa.core.flow

import app.bharosa.core.RecipeId

/**
 * Slots for a tap on the big-button list (ladder rung 4), where nobody said a
 * time or a place. Each matches its button's label in Recipes.labels:
 * "Alarm at 6 in the morning", "Add a doctor's visit" (the calendar recipe's
 * default title, tomorrow at 10), "Way to the hospital" (the route default).
 */
object BigButtons {
    fun slots(id: RecipeId): Map<String, String> = when (id) {
        RecipeId.SET_ALARM -> mapOf("hour" to "6", "minute" to "0")
        else -> emptyMap()
    }
}
