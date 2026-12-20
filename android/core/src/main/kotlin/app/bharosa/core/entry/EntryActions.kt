package app.bharosa.core.entry

/**
 * The Intent action of each way into Bharosa's screen (app/Entry.kt).
 *
 * Android treats two PendingIntents as one when their intents are equal by
 * `Intent.filterEquals` (action, data, type, component, categories; extras
 * don't count). The widget's mic and the Quick Settings tile both open the
 * same screen with request code 0, so without their own action
 * FLAG_UPDATE_CURRENT let one overwrite the other's extras and the readout
 * could say "tile" for a widget tap (review O7). Each way in gets its own
 * action here; the screen reads only the extras, never these actions.
 */
object EntryActions {
    private const val PREFIX = "app.bharosa."

    /** Open listening, from [from] (Entry.FROM_WIDGET, FROM_TILE, FROM_BUBBLE, FROM_ASSISTANT). */
    fun listen(from: String): String = PREFIX + "LISTEN." + from

    /** A widget shortcut: one action per shortcut, so the launcher keeps three separate taps. */
    fun task(s: Shortcut): String = PREFIX + "TASK." + s.id
}
