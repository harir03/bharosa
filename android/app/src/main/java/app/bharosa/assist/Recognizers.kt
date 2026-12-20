package app.bharosa.assist

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import app.bharosa.core.entry.RecognizerPick

/**
 * Once Bharosa is picked as the digital assistant, Android makes Bharosa's
 * own recognition service ([BharosaRecognition]) the phone's default speech
 * recognizer. That service only passes requests on, so Bharosa itself asks a
 * real recognizer by name here (rules in core/entry/RecognizerPick).
 * Phone-only, untested.
 */
object Recognizers {
    /** Settings.Secure.VOICE_RECOGNITION_SERVICE (hidden constant). */
    private const val DEFAULT_KEY = "voice_recognition_service"

    fun installed(ctx: Context): List<RecognizerPick.Service> = try {
        ctx.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
            .mapNotNull { it.serviceInfo }.map { RecognizerPick.Service(it.packageName, it.name) }
    } catch (_: RuntimeException) { emptyList() }

    private fun systemDefault(ctx: Context): RecognizerPick.Service? = try {
        RecognizerPick.parse(Settings.Secure.getString(ctx.contentResolver, DEFAULT_KEY))
    } catch (_: RuntimeException) { null }

    /** Bharosa holds the digital assistant role (Android 10+). */
    fun holdsAssistant(ctx: Context): Boolean = try {
        ctx.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
    } catch (_: RuntimeException) { false }

    /** The phone's default recognizer is Bharosa's own pass-through (or may be: the setting can't be read but Bharosa is the assistant). */
    fun ownIsDefault(ctx: Context): Boolean {
        val d = systemDefault(ctx)
        return if (d != null) d.pkg == ctx.packageName else holdsAssistant(ctx)
    }

    /** A real recognizer on this phone, never Bharosa's own; null when there is none. */
    fun other(ctx: Context): ComponentName? =
        RecognizerPick.pick(installed(ctx), ctx.packageName, systemDefault(ctx))?.let { ComponentName(it.pkg, it.cls) }

    /** True when something other than Bharosa's pass-through can listen. */
    fun available(ctx: Context): Boolean =
        if (installed(ctx).any { it.pkg == ctx.packageName }) other(ctx) != null else SpeechRecognizer.isRecognitionAvailable(ctx)

    /** A recognizer for Bharosa's own listening: the phone's default, unless that is Bharosa's pass-through. Main thread. */
    fun create(ctx: Context): SpeechRecognizer {
        if (ownIsDefault(ctx)) other(ctx)?.let { return SpeechRecognizer.createSpeechRecognizer(ctx, it) }
        return SpeechRecognizer.createSpeechRecognizer(ctx)
    }
}
