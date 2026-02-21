package com.orami.data.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.orami.domain.repository.VoiceProcessor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

private const val TAG = "OramiVoice"

@Singleton
class AndroidVoiceProcessor @Inject constructor(
    @ApplicationContext private val context: Context
) : VoiceProcessor {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        mainHandler.post {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.FRANCE
                    ttsReady = true
                } else {
                    Log.e(TAG, "TTS init échoué, status=$status")
                }
            }
        }
    }

    override fun listen(): Flow<String> = callbackFlow {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            close(VoiceException("Reconnaissance vocale non disponible", -1))
            return@callbackFlow
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        mainHandler.post {
            try {
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}

                    override fun onError(error: Int) {
                        val message = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH       -> "Aucune parole détectée"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Délai dépassé"
                            SpeechRecognizer.ERROR_AUDIO          -> "Erreur audio"
                            SpeechRecognizer.ERROR_NETWORK        -> "Erreur réseau"
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT-> "Timeout réseau"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permission micro manquante"
                            SpeechRecognizer.ERROR_CLIENT         -> "Erreur client"
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY-> "Recognizer occupé"
                            SpeechRecognizer.ERROR_SERVER         -> "Erreur serveur"
                            else -> "Erreur reconnaissance ($error)"
                        }
                        if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            channel.close()
                        } else {
                            Log.e(TAG, "Erreur STT : $message (code=$error)")
                            close(VoiceException(message, error))
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) trySend(text)
                        channel.close()
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                        if (!partial.isNullOrBlank()) trySend(partial)
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Erreur démarrage STT", e)
                close(VoiceException("Erreur: ${e.message}", -1))
            }
        }

        awaitClose {
            mainHandler.post {
                try {
                    speechRecognizer?.cancel()
                    speechRecognizer?.destroy()
                } catch (_: Exception) {}
                speechRecognizer = null
            }
        }
    }

    override suspend fun speak(text: String): Unit = suspendCancellableCoroutine { cont ->
        if (!ttsReady || tts == null) {
            Log.w(TAG, "TTS non prêt, parole ignorée")
            cont.resume(Unit)
            return@suspendCancellableCoroutine
        }

        val utteranceId = "orami_${System.currentTimeMillis()}"
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId && cont.isActive) cont.resume(Unit)
            }
            @Deprecated("Deprecated in API")
            override fun onError(id: String?) {
                Log.e(TAG, "Erreur TTS")
                if (id == utteranceId && cont.isActive) cont.resume(Unit)
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.e(TAG, "Erreur TTS code=$errorCode")
                if (cont.isActive) cont.resume(Unit)
            }
        })
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        cont.invokeOnCancellation { tts?.stop() }
    }

    override fun stop() {
        mainHandler.post {
            try {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            } catch (_: Exception) {}
            speechRecognizer = null
        }
        tts?.stop()
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
    }
}

class VoiceException(message: String, val errorCode: Int) : Exception(message)
