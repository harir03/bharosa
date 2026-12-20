package app.bharosa.core.entry

/**
 * A picture shared to Bharosa (Share > "Check with Bharosa") arrives as an
 * address any app can put in the intent. Bharosa opens it with its own rights,
 * so an address may only be one another app hands over: a content:// address
 * of another app's provider. Refused (security review, 20 Dec):
 * - file:// and any other scheme: it would open Bharosa's own private files
 *   (the step log, the trusted list), which could then be attached to a
 *   message for a trusted person;
 * - Bharosa's own providers;
 * - the phone's contacts, calendar, messages, call log and settings
 *   providers, which Bharosa may read with its own permissions but which are
 *   never a picture.
 * Pure rules; ui2/app/EntryIntents and MainActivity.onShared ask [acceptable].
 */
object SharedUri {
    /** Providers that hold the phone's personal data, never a shared picture. */
    val PERSONAL_DATA = setOf(
        "com.android.contacts", "contacts", "icc",
        "com.android.calendar", "calendar",
        "sms", "mms", "mms-sms", "com.android.mms", "call_log", "com.android.voicemail",
        "settings", "telephony",
    )

    fun acceptable(scheme: String?, authority: String?, ownPackage: String): Boolean {
        if (!scheme.equals("content", ignoreCase = true)) return false
        val a = authority?.trim()?.lowercase()?.substringAfterLast('@')?.takeIf { it.isNotEmpty() } ?: return false
        val own = ownPackage.lowercase()
        if (a == own || a.startsWith("$own.")) return false
        return a !in PERSONAL_DATA
    }
}
