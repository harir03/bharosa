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
        // Added 20 Dec: each matches its label in Recipes.labels.
        RecipeId.TIMER -> mapOf("minutes" to "5")
        RecipeId.OPEN_APP -> mapOf("app" to "WhatsApp")
        RecipeId.CALL_FAMILY -> mapOf("relation" to "son")
        else -> emptyMap()
    }
}
