package org.ghumighumi.app

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/** Selects an installed system TTS voice reported as not requiring a network. */
internal class AndroidVoiceOutput(private val context: Context) : VoiceOutput {
    private val handler = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var generation = 0L

    override fun speak(text: String, languageTag: String, onDone: () -> Unit, onError: () -> Unit) {
        check(Looper.myLooper() == Looper.getMainLooper())
        stop()
        val current = ++generation
        val utteranceId = UUID.randomUUID().toString()
        try {
            engine = TextToSpeech(context) { status ->
                handler.post {
                    if (generation != current) return@post
                    try {
                        val tts = engine ?: throw IllegalStateException("TTS not initialized")
                        if (status != TextToSpeech.SUCCESS) throw IllegalStateException("TTS unavailable")
                        val requested = Locale.forLanguageTag(languageTag)
                        val voice = tts.voices.orEmpty()
                            .filter { it.locale.language == requested.language && !it.isNetworkConnectionRequired &&
                                !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
                            .sortedWith(compareByDescending<android.speech.tts.Voice> { it.locale.country == requested.country }
                                .thenByDescending { it.quality }.thenBy { it.name })
                            .firstOrNull() ?: throw IllegalStateException("No installed offline voice")
                        if (tts.setVoice(voice) != TextToSpeech.SUCCESS) throw IllegalStateException("Voice selection failed")
                        val selected = tts.voice ?: throw IllegalStateException("No selected voice")
                        if (selected.isNetworkConnectionRequired || selected.locale.language != requested.language ||
                            selected.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
                            throw IllegalStateException("Offline voice selection failed")
                        tts.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) = Unit
                            override fun onDone(id: String?) { handler.post { if (generation == current && id == utteranceId) { stop(); onDone() } } }
                            @Deprecated("Deprecated in Android")
                            override fun onError(id: String?) { handler.post { if (generation == current && id == utteranceId) { stop(); onError() } } }
                            override fun onError(id: String?, errorCode: Int) { onError(id) }
                        })
                        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId) != TextToSpeech.SUCCESS)
                            throw IllegalStateException("TTS failed")
                    } catch (_: RuntimeException) { stop(); onError() }
                }
            }
        } catch (_: RuntimeException) { stop(); onError() }
    }

    override fun stop() {
        check(Looper.myLooper() == Looper.getMainLooper())
        generation++
        val old = engine
        engine = null
        if (old != null) {
            try { old.stop() } catch (_: RuntimeException) { }
            try { old.shutdown() } catch (_: RuntimeException) { }
        }
    }
}
