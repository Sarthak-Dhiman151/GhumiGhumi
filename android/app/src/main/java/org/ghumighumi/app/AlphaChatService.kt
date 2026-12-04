package org.ghumighumi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.withLock
import org.ghumighumi.llm.LocalSession
import org.ghumighumi.llm.InferenceProfile
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

internal enum class AlphaStage { IDLE, LOADING, GENERATING, STOPPING, COMPLETE, CANCELLED, FAILED }
internal enum class AlphaFailure { MISSING_MODEL, INVALID_MODEL, MODEL_CHANGED, MEMORY, RUNTIME, CONTEXT, MODEL_LOAD, TEMPLATE, GENERATION }
internal data class AlphaResult(val id: Long = -1, val stage: AlphaStage = AlphaStage.IDLE,
                                val text: String = "", val failure: AlphaFailure? = null)
internal object AlphaChatState {
    val mutable = MutableStateFlow(AlphaResult())
    val state = mutable.asStateFlow()
}

/** Debug-only, opt-in ungrounded preview. No prompts cross an Android intent boundary. */
internal class AlphaChatService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val binder = LocalBinder()
    private var job: Job? = null
    private var busy = false
    @Volatile private var session: LocalSession? = null
    inner class LocalBinder : Binder() { val service get() = this@AlphaChatService }
    override fun onBind(intent: Intent?): IBinder = binder
    override fun onCreate() {
        super.onCreate()
        val channel = "alpha_chat"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, getString(R.string.alpha_chat_title), NotificationManager.IMPORTANCE_LOW))
        startForeground(304, Notification.Builder(this, channel).setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.alpha_chat_notification)).setSmallIcon(android.R.drawable.ic_dialog_info).build())
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    /** Main thread only. Model ID is resolved locally; the prompt is never put in an intent. */
    fun submit(id: Long, modelId: String, prompt: String): Boolean {
        check(Looper.myLooper() == Looper.getMainLooper())
        if (!BuildConfig.DEBUG || busy || id < 0 || prompt.isBlank() || prompt.toByteArray(Charsets.UTF_8).size > 16384) return false
        val model = ModelCatalog.find(modelId) ?: return false
        busy = true
        AlphaChatState.mutable.value = AlphaResult(id, AlphaStage.LOADING)
        // UNDISPATCHED enters try/finally before control returns, even if immediately cancelled.
        job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(Dispatchers.IO) {
                    ModelFiles.mutex.withLock {
                        val current = currentCoroutineContext()
                        if (ModelSelection.selected(applicationContext)?.id != model.id) throw AlphaChatException(AlphaFailure.MODEL_CHANGED)
                        val file = ModelFiles.installed(File(filesDir, "models"), model.config)
                        when (ModelFiles.verify(file, model.config.sizeBytes, model.config.sha256) { current.ensureActive() }) {
                            ModelFiles.Integrity.MISSING -> throw AlphaChatException(AlphaFailure.MISSING_MODEL)
                            ModelFiles.Integrity.INVALID, ModelFiles.Integrity.UNREADABLE -> throw AlphaChatException(AlphaFailure.INVALID_MODEL)
                            ModelFiles.Integrity.VERIFIED -> Unit
                        }
                        current.ensureActive()
                        val profile = when (model.id) {
                            "qwen" -> InferenceProfile.QWEN3
                            "bharat" -> InferenceProfile.BHARAT
                            else -> InferenceProfile.DEFAULT
                        }
                        val opened = LocalSession.open(file.absolutePath, profile)
                        var latestText = ""
                        try {
                            session = opened
                            current.ensureActive()
                            AlphaChatState.mutable.update { if (it.id == id) it.copy(stage = AlphaStage.GENERATING) else it }
                            val input = if (model.id == "qwen") "$prompt\n/no_think" else prompt
                            var emitted = false
                            val updates = StreamUpdateGate()
                            val success = opened.generate(input.toByteArray(Charsets.UTF_8)) { bytes ->
                                if (current.isActive) {
                                    latestText = decodeCompleteUtf8(bytes)
                                    if (latestText.isNotBlank()) emitted = true
                                    if (updates.shouldPublish(SystemClock.elapsedRealtime())) {
                                        AlphaChatState.mutable.update {
                                            if (it.id == id && it.stage == AlphaStage.GENERATING) it.copy(text = latestText) else it
                                        }
                                    }
                                }
                            }
                            current.ensureActive()
                            if (!success || !emitted) throw AlphaChatException(AlphaFailure.GENERATION)
                        } finally {
                            // Always flush the last cumulative chunk, including when cancellation interrupts generation.
                            AlphaChatState.mutable.update {
                                if (it.id == id && it.stage in listOf(AlphaStage.GENERATING, AlphaStage.STOPPING))
                                    it.copy(text = latestText) else it
                            }
                            session = null; opened.close()
                        }
                    }
                }
                AlphaChatState.mutable.update { if (it.id == id) it.copy(stage = AlphaStage.COMPLETE) else it }
            } catch (_: CancellationException) {
                AlphaChatState.mutable.update { if (it.id == id) it.copy(stage = AlphaStage.CANCELLED) else it }
            } catch (error: AlphaChatException) {
                fail(id, error.failure)
            } catch (error: IllegalStateException) {
                fail(id, classifyAlphaError(error.message))
            } catch (_: OutOfMemoryError) {
                fail(id, AlphaFailure.MEMORY)
            } catch (_: LinkageError) {
                fail(id, AlphaFailure.RUNTIME)
            } catch (_: Exception) {
                fail(id, AlphaFailure.GENERATION)
            } finally { busy = false }
        }
        return true
    }

    private fun fail(id: Long, reason: AlphaFailure) {
        AlphaChatState.mutable.update { if (it.id == id) it.copy(stage = AlphaStage.FAILED, failure = reason) else it }
    }

    fun cancel(id: Long) {
        check(Looper.myLooper() == Looper.getMainLooper())
        if (!busy || AlphaChatState.mutable.value.id != id) return
        AlphaChatState.mutable.update { it.copy(stage = AlphaStage.STOPPING) }
        session?.cancel()
        job?.cancel()
    }
    override fun onDestroy() {
        session?.cancel(); job?.cancel(); scope.cancel()
        super.onDestroy()
    }
}

/** Discard an incomplete trailing UTF-8 sequence while a token is being streamed. */
internal fun decodeCompleteUtf8(bytes: ByteArray): String = Charsets.UTF_8.newDecoder()
    .onMalformedInput(CodingErrorAction.IGNORE).onUnmappableCharacter(CodingErrorAction.IGNORE)
    .decode(ByteBuffer.wrap(bytes)).toString()

internal class AlphaChatException(val failure: AlphaFailure) : Exception()

/** Native messages are mapped to fixed descriptions, never displayed as raw logs or prompts. */
internal fun classifyAlphaError(message: String?): AlphaFailure = when (message) {
    "Context exceeds token budget" -> AlphaFailure.CONTEXT
    "Model could not be loaded", "Model context could not be created" -> AlphaFailure.MODEL_LOAD
    "GGUF lacks a chat template", "GGUF has no supported embedded chat template",
    "Unsupported chat template", "Chat template formatting failed" -> AlphaFailure.TEMPLATE
    else -> AlphaFailure.GENERATION
}
