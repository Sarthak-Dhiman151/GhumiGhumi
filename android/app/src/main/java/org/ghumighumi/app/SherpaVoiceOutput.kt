package org.ghumighumi.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.k2fsa.sherpa.onnx.*
import java.io.File
import java.util.concurrent.Executors

/** Piper VITS playback through sherpa-onnx; synthesize and play on a worker. */
internal class SherpaVoiceOutput(private val context: Context) : VoiceOutput {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var generation = 0L
    private var closed = false
    private var track: AudioTrack? = null
    private fun current(id: Long) = synchronized(lock) { !closed && generation == id }
    override fun speak(text: String, languageTag: String, onDone: () -> Unit, onError: () -> Unit) {
        stop()
        if (!languageTag.startsWith("hi") || !VoicePack.ready(context)) { onError(); return }
        val id = synchronized(lock) { if (closed) return; ++generation }
        executor.execute {
            var tts: OfflineTts? = null; var audioTrack: AudioTrack? = null
            try {
                if (!current(id)) return@execute
                val root = File(VoicePack.dir(context), VoicePack.PIPER_ROOT)
                tts = OfflineTts(config = OfflineTtsConfig(model = OfflineTtsModelConfig(
                    vits = OfflineTtsVitsModelConfig(model = File(root, "hi_IN-pratham-medium.onnx").absolutePath,
                        tokens = File(root, "tokens.txt").absolutePath, dataDir = File(root, "espeak-ng-data").absolutePath), numThreads = 2)))
                if (!current(id)) return@execute
                val audio = tts.generateWithCallback(text = text.take(2000)) { if (current(id)) 1 else 0 }
                if (!current(id)) return@execute
                check(audio.samples.isNotEmpty() && audio.sampleRate in 8000..48000)
                val min = AudioTrack.getMinBufferSize(audio.sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
                check(min > 0)
                audioTrack = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(audio.sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build())
                    .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(maxOf(min, 8192)).build()
                check(audioTrack.state == AudioTrack.STATE_INITIALIZED)
                synchronized(lock) {
                    if (closed || generation != id) return@execute
                    track = audioTrack
                    audioTrack.play()
                }
                var offset = 0
                while (current(id) && offset < audio.samples.size) {
                    val n = audioTrack.write(audio.samples, offset, minOf(4096, audio.samples.size - offset), AudioTrack.WRITE_BLOCKING)
                    check(n > 0); offset += n
                }
                val deadline = SystemClock.elapsedRealtime() + 2000 + audio.samples.size * 1000L / audio.sampleRate
                while (current(id) && audioTrack.playbackHeadPosition.toLong() < audio.samples.size && SystemClock.elapsedRealtime() < deadline)
                    SystemClock.sleep(20)
                if (current(id)) {
                    check(audioTrack.playbackHeadPosition.toLong() >= audio.samples.size)
                    main.post { if (current(id)) onDone() }
                }
            } catch (_: Exception) { main.post { if (current(id)) onError() } }
              catch (_: LinkageError) { main.post { if (current(id)) onError() } }
            finally {
                synchronized(lock) { if (track === audioTrack) track = null }
                try { audioTrack?.stop() } catch (_: Exception) { }
                audioTrack?.release(); tts?.release()
            }
        }
    }
    override fun stop() { synchronized(lock) { generation++; try { track?.stop() } catch (_: Exception) { } } }
    override fun close() { synchronized(lock) { closed = true }; stop(); executor.shutdown() }
}
