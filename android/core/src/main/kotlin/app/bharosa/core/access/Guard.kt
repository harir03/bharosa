package app.bharosa.core.access

/** Why Bharosa will not touch this screen at all. */
enum class Refusal(val readout: String) {
    LOCKED("phone is locked"),
    SCREEN_OFF("screen is off"),
    NOT_AN_APP_WINDOW("not an app window"),
    BLOCKED_APP("permission dialog, installer or system UI"),
    OWN_APP("Bharosa's own screen"),
    PASSWORD_FIELD("a password field is on screen"),
    PRIVATE_SCREEN("screen shows an OTP, PIN, card or password"),
}

/**
 * The hard floor under every recipe: screens Bharosa never acts on, and
 * buttons it never presses, whatever a recipe or a model says.
 * Hindi and Telugu words need a native check (as elsewhere in core).
 */
object Guard {
    const val OWN_PACKAGE = "app.bharosa"

    /** Never act here: permission dialogs, installers, system UI (and Bharosa itself, below). */
    val BLOCKED_PACKAGES = setOf(
        "com.android.permissioncontroller", "com.google.android.permissioncontroller",
        "com.android.packageinstaller", "com.google.android.packageinstaller",
        "com.android.systemui",
    )

    /**
     * Android's runtime permission dialog. Bharosa never presses anything in
     * it, but during onboarding, after the person tapped Allow in Bharosa,
     * the guide may point at the dialog's own Allow button
     * ([refuse] with pointInPermissionDialog). Installers and system UI stay refused.
     */
    val PERMISSION_DIALOG_PACKAGES = setOf("com.android.permissioncontroller", "com.google.android.permissioncontroller")

    /** android.text.InputType class|variation of password fields: text password, visible, web, number password. */
    private val SENSITIVE_INPUT = setOf(0x81, 0x91, 0xe1, 0x12)
    fun sensitiveInput(type: Int) = (type and 0xfff) in SENSITIVE_INPUT

    private fun words(vararg w: String) = w.toList()

    /** A button whose label has one of these is never pressed (it pays, sends, deletes, installs or signs in). */
    val RISKY_EN = words(
        "pay", "payment", "send", "delete", "remove", "uninstall", "install", "buy", "purchase", "order",
        "transfer", "sign in", "log in", "login", "sign up", "subscribe", "share", "accept", "agree",
        "confirm", "submit", "call", "upi", "checkout", "erase", "reset", "format", "clear data", "clear storage",
    )
    val RISKY_INDIC = words(
        "भुगतान", "भेजें", "भेजो", "भेजिए", "हटाएं", "हटाएँ", "हटाओ", "डिलीट", "खरीदें", "ऑर्डर", "ट्रांसफर",
        "लॉग इन", "साइन इन", "इंस्टॉल", "शेयर", "रीसेट",
        "చెల్లించు", "చెల్లింపు", "పంపు", "పంపండి", "తొలగించు", "తొలగించండి", "కొను", "కొనండి", "ఆర్డర్",
        "బదిలీ", "లాగిన్", "ఇన్‌స్టాల్", "షేర్", "రీసెట్",
    )

    /** A screen showing one of these is not read further and not touched. */
    val PRIVATE_EN = words(
        "otp", "one-time password", "one time password", "verification code", "cvv", "card number",
        "upi pin", "mpin", "atm pin", "password", "passcode", "aadhaar", "account number",
    )
    val PRIVATE_INDIC = words("ओटीपी", "पासवर्ड", "पिन", "ఓటీపీ", "పాస్‌వర్డ్", "పిన్")

    private val enRisky = RISKY_EN.map { Regex("(?<![a-z])" + Regex.escape(it) + "(?![a-z])") }
    private val enPrivate = PRIVATE_EN.map { Regex("(?<![a-z])" + Regex.escape(it) + "(?![a-z])") }

    fun risky(label: String): Boolean {
        val l = label.lowercase()
        return enRisky.any { it.containsMatchIn(l) } || RISKY_INDIC.any { it in label }
    }

    fun private(label: String): Boolean {
        val l = label.lowercase()
        return enPrivate.any { it.containsMatchIn(l) } || PRIVATE_INDIC.any { it in label }
    }

    /**
     * Null when the screen may be acted on; otherwise the first reason it may not.
     * [pointInPermissionDialog] lets the guide (which only points) read the
     * runtime permission dialog; every other rule still holds, and the tap job never passes it.
     */
    fun refuse(s: Screen, pointInPermissionDialog: Boolean = false): Refusal? = when {
        s.locked -> Refusal.LOCKED
        !s.screenOn -> Refusal.SCREEN_OFF
        s.pkg == OWN_PACKAGE -> Refusal.OWN_APP
        s.pkg in BLOCKED_PACKAGES && !(pointInPermissionDialog && s.pkg in PERMISSION_DIALOG_PACKAGES) -> Refusal.BLOCKED_APP
        s.window != WindowKind.APP -> Refusal.NOT_AN_APP_WINDOW
        s.nodes.any { it.visible && (it.password || (it.editable && sensitiveInput(it.inputType))) } -> Refusal.PASSWORD_FIELD
        s.nodes.any { it.visible && private(it.label) } -> Refusal.PRIVATE_SCREEN
        else -> null
    }
}
