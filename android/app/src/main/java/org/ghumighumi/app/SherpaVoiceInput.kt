package org.ghumighumi.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import com.k2fsa.sherpa.onnx.*
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.sqrt

/** Hindi-only, bounded offline NeMo-CTC recognition. No audio files are written. */
internal class SherpaVoiceInput(private val context: Context) : VoiceInput {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var generation = 0L
    private var closed = false
    private var recorder: AudioRecord? = null
    private fun current(id: Long) = synchronized(lock) { !closed && generation == id }
    override fun listen(languageTag: String, onResult: (String) -> Unit, onError: (VoiceInputError) -> Unit) {
        stop()
        if (!languageTag.startsWith("hi") || !VoicePack.ready(context)) { onError(VoiceInputError.UNAVAILABLE); return }
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onError(VoiceInputError.PERMISSION_DENIED); return
        }
        val id = synchronized(lock) { if (closed) return; ++generation }
        executor.execute {
            var recognizer: OfflineRecognizer? = null
            var record: AudioRecord? = null
            try {
                if (!current(id)) return@execute
                val dir = VoicePack.dir(context)
                recognizer = OfflineRecognizer(config = OfflineRecognizerConfig(modelConfig = OfflineModelConfig(
                    nemo = OfflineNemoEncDecCtcModelConfig(model = File(dir, "asr.onnx").absolutePath),
                    tokens = File(dir, "asr-tokens.txt").absolutePath, numThreads = 2)))
                if (!current(id)) return@execute
                val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                check(min > 0)
                record = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 6400))
                check(record.state == AudioRecord.STATE_INITIALIZED)
                synchronized(lock) {
                    if (closed || generation != id) return@execute
                    recorder = record
                    record.startRecording()
                }
                val samples = FloatArray(16000 * 12)
                val chunk = ShortArray(1600); var used = 0; var speech = false; var quiet = 0
                while (current(id) && used < samples.size) {
                    val n = record.read(chunk, 0, minOf(chunk.size, samples.size - used))
                    if (n <= 0) throw IllegalStateException("Microphone read failed")
                    var sum = 0.0
                    for (i in 0 until n) { val x = chunk[i] / 32768f; samples[used++] = x; sum += x * x }
                    if (sqrt(sum / n) >= 0.015) { speech = true; quiet = 0 } else quiet += n
                    if ((speech && quiet >= 19200) || (!speech && used >= 96000)) break
                }
                synchronized(lock) { if (recorder === record) recorder = null }
                try { record.stop() } catch (_: IllegalStateException) { }
                record.release(); record = null
                if (!current(id)) return@execute
                if (!speech) { main.post { if (current(id)) onError(VoiceInputError.NO_SPEECH) }; return@execute }
                val stream = recognizer.createStream()
                val text = try { stream.acceptWaveform(samples.copyOf(used), 16000); recognizer.decode(stream); recognizer.getResult(stream).text }
                    finally { stream.release() }
                main.post { if (current(id)) onResult(text) }
            } catch (_: Exception) { main.post { if (current(id)) onError(VoiceInputError.OTHER) } }
              catch (_: LinkageError) { main.post { if (current(id)) onError(VoiceInputError.UNAVAILABLE) } }
            finally {
                synchronized(lock) { if (recorder === record) recorder = null }
                try { record?.stop() } catch (_: Exception) { }
                record?.release(); recognizer?.release()
            }
        }
    }
    override fun stop() {
        synchronized(lock) { generation++; try { recorder?.stop() } catch (_: Exception) { } }
    }
    override fun close() { synchronized(lock) { closed = true }; stop(); executor.shutdown() }
}
