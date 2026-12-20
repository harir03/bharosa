package app.bharosa.assist

import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

/**
 * Bharosa as the phone's digital assistant (Settings, Apps, Default apps,
 * Digital assistant app). Holding the side key or the home button then opens
 * [BharosaSession]: a sheet over the current app that listens at once and
 * can read that screen for "is this a scam?". It does not open on the lock
 * screen (res/xml/voice_interaction_service.xml). Phone-only, untested.
 */
class BharosaAssist : VoiceInteractionService()

/** Makes one [BharosaSession] each time the side key is held. */
class BharosaSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = BharosaSession(this)
}
