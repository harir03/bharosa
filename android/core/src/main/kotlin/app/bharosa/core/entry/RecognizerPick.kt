package app.bharosa.core.entry

/**
 * Android only lets an app be the digital assistant when it declares a speech
 * recognition service, and once it is picked Android makes that service the
 * phone's default recognizer. Bharosa's own one (app/assist/BharosaRecognition)
 * only passes the request on to a real recognizer on the phone; this picks
 * which, so Bharosa's listening and other apps' voice typing keep working.
 */
object RecognizerPick {

    /** A recognition service on the phone: package and class. */
    data class Service(val pkg: String, val cls: String)

    /** Known good recognizers, best first: the on-device one, then Google's app, then the speech services app. */
    val PREFERRED = listOf("com.google.android.as", "com.google.android.googlequicksearchbox", "com.google.android.tts")

    /**
     * The recognizer to use instead of the phone's default: the default when it
     * is someone else's, else the best known one, else any other app's.
     * Null when only Bharosa's own service is there (then nothing can listen).
     */
    fun pick(installed: List<Service>, ownPkg: String, default: Service?): Service? {
        val others = installed.filter { it.pkg != ownPkg }
        if (default != null && default.pkg != ownPkg && others.any { it == default }) return default
        for (p in PREFERRED) others.firstOrNull { it.pkg == p }?.let { return it }
        return others.firstOrNull()
    }

    /** "pkg/cls" as Settings stores it (cls may start with "."), or null. */
    fun parse(flat: String?): Service? {
        val s = flat?.trim().orEmpty()
        val slash = s.indexOf('/')
        if (slash <= 0 || slash == s.length - 1) return null
        val pkg = s.substring(0, slash)
        val cls = s.substring(slash + 1).let { if (it.startsWith(".")) pkg + it else it }
        return Service(pkg, cls)
    }
}
