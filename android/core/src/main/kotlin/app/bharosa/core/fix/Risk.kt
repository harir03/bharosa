package app.bharosa.core.fix

import app.bharosa.core.RecipeId

/**
 * Which recipes wait for a spoken yes: every one (review B8).
 *
 * Every Fix recipe changes the phone. Every Do recipe changes it too, or
 * creates something: an alarm or a calendar event is read back first, and so
 * are the torch, volume up and opening a route, each with a question that
 * names the result ([DoAsk.question]: "Shall I turn the torch on?").
 *
 * Why the Do recipes ask as well: three review rounds showed that lists of
 * ways to say "no", "later" or "less" keep missing cases ("volume kam",
 * "torch veyakandi", "turn on the torch no wait"). With a yes in front of
 * every recipe, a refusal the matcher misses can only cost a question, never
 * an action, because the answer goes through [app.bharosa.core.Confirm.read],
 * which is a whitelist.
 *
 * Version one has no recipe that sends, pays, calls or shares; any such
 * recipe would need more than a yes and must be designed here first.
 * PHONE_FULL is the one recipe that removes anything, and it gets more than
 * a yes: it only moves videos older than a year (not favourites) to the
 * bin, Android asks again in its own dialog (MediaStore.createTrashRequest),
 * and the bin keeps them for about 30 days (Storage.kt).
 */
object Risk {
    fun needsYes(@Suppress("UNUSED_PARAMETER") id: RecipeId): Boolean = true
}
