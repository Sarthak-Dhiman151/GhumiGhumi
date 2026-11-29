package org.ghumighumi.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Uses only the platform's explicit on-device recognizer; never falls back to the default service. */
internal class AndroidVoiceInput(private val context: Context) : VoiceInput {
    private var recognizer: SpeechRecognizer? = null
    private var generation = 0L

    override fun listen(languageTag: String, onResult: (String) -> Unit, onError: (VoiceInputError) -> Unit) {
        check(Looper.myLooper() == Looper.getMainLooper())
        stop()
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onError(VoiceInputError.PERMISSION_DENIED); return
        }
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            onError(VoiceInputError.UNAVAILABLE); return
        }
        val current = ++generation
        try {
            val engine = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            recognizer = engine
            engine.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                override fun onResults(results: Bundle?) {
                    if (generation != current) return
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    stop()
                    onResult(text)
                }
                override fun onError(error: Int) {
                    if (generation != current) return
                    stop()
                    val reason = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceInputError.NO_SPEECH
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceInputError.PERMISSION_DENIED
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> VoiceInputError.UNAVAILABLE
                        else -> VoiceInputError.OTHER
                    }
                    onError(reason)
                }
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            engine.startListening(intent)
        } catch (_: RuntimeException) {
            stop()
            onError(VoiceInputError.UNAVAILABLE)
        }
    }

    override fun stop() {
        check(Looper.myLooper() == Looper.getMainLooper())
        generation++
        val old = recognizer
        recognizer = null
        if (old != null) {
            try { old.cancel() } catch (_: RuntimeException) { }
            try { old.destroy() } catch (_: RuntimeException) { }
        }
    }
}
