package app.bharosa.core.ui

import app.bharosa.core.RecipeId

/** Facts the "Shall I…?" card shows before the yes. */
object AskFacts {
    /**
     * Recipes whose undo is null in app/.../Recipes.kt (Recipe.undo is not
     * overridden): the card says "this one cannot be undone" for them.
     * AskFactsTest reads Recipes.kt and keeps this list right.
     */
    val NO_UNDO: Set<RecipeId> = setOf(
        RecipeId.MESSAGES_LATE, RecipeId.DATA_SAVER, RecipeId.PHONE_FULL, RecipeId.CALENDAR_ADD, RecipeId.NAVIGATE,
        RecipeId.BLUETOOTH_AUDIO, RecipeId.WIFI_OFF, RecipeId.MIC_BLOCKED, RecipeId.CAMERA_BLOCKED, RecipeId.KEYBOARD_LANGUAGE,
        RecipeId.OPEN_APP, RecipeId.CALL_FAMILY, RecipeId.CALENDAR_TODAY,
    )

    fun canUndo(id: RecipeId): Boolean = id !in NO_UNDO
}
