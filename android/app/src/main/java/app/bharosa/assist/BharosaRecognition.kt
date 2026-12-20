package app.bharosa.assist

import android.content.Intent
import android.os.Bundle
import android.os.RemoteException
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * The speech recognition service Android requires before it lets an app be
 * the digital assistant. Android then makes it the phone's default
 * recognizer, so other apps (a keyboard's voice typing, a search box) may
 * send it their requests. It recognizes nothing itself: it passes each one on
 * to the phone's real recognizer ([Recognizers.other]) and passes the answers
 * back, unchanged. Nothing is kept. Phone-only, untested.
 */
class BharosaRecognition : RecognitionService() {
    private var rec: SpeechRecognizer? = null

    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        listener ?: return
        rec?.destroy(); rec = null
        val target = Recognizers.other(this)
        if (target == null || recognizerIntent == null) { safe { listener.error(SpeechRecognizer.ERROR_CLIENT) }; return }
        val r = try { SpeechRecognizer.createSpeechRecognizer(this, target) } catch (_: RuntimeException) {
            safe { listener.error(SpeechRecognizer.ERROR_CLIENT) }; return
        }
        rec = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = safe { listener.readyForSpeech(params ?: Bundle()) }
            override fun onBeginningOfSpeech() = safe { listener.beginningOfSpeech() }
            override fun onRmsChanged(rmsdB: Float) = safe { listener.rmsChanged(rmsdB) }
            override fun onBufferReceived(buffer: ByteArray?) = safe { if (buffer != null) listener.bufferReceived(buffer) }
            override fun onEndOfSpeech() = safe { listener.endOfSpeech() }
            override fun onError(error: Int) { safe { listener.error(error) }; done(r) }
            override fun onResults(results: Bundle?) { safe { listener.results(results ?: Bundle()) }; done(r) }
            override fun onPartialResults(partialResults: Bundle?) = safe { if (partialResults != null) listener.partialResults(partialResults) }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(recognizerIntent)
    }

    override fun onStopListening(listener: Callback?) { rec?.stopListening() }

    override fun onCancel(listener: Callback?) { rec?.cancel(); rec?.destroy(); rec = null }

    override fun onDestroy() { rec?.destroy(); rec = null; super.onDestroy() }

    private fun done(r: SpeechRecognizer) { if (rec === r) { r.destroy(); rec = null } }

    private inline fun safe(f: () -> Unit) { try { f() } catch (_: RemoteException) { } catch (_: RuntimeException) { } }
}
