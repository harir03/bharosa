package app.bharosa.core.fix

import app.bharosa.core.RecipeId

/**
 * Which recipes wait for a spoken yes. Every Fix recipe changes the phone.
 * Do recipes that create something (an alarm, a calendar event) read it back
 * first. Torch, volume up and opening a route change nothing lasting and
 * create nothing, so they run straight away. Version one has no recipe that
 * sends, pays, deletes, calls or shares; any such recipe must be added here.
 */
object Risk {
    private val DO_NEEDS_YES = setOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD)

    fun needsYes(id: RecipeId): Boolean = id.kind == RecipeId.Kind.FIX || id in DO_NEEDS_YES
}
