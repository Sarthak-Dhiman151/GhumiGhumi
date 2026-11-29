package org.ghumighumi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.Looper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.ghumighumi.llm.LocalSession
import java.io.File
import java.security.MessageDigest

/** Non-exported experimental host. Travel output is not exposed while the release gate is closed. */
internal class InferenceService : Service() {
    sealed interface State {
        data object Idle : State
        data object Blocked : State
        data object Loading : State
        data object Generating : State
        data object Completed : State
        data object Cancelled : State
        data object Failed : State
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var session: LocalSession? = null
    private var job: Job? = null
    private var shuttingDown = false
    private var foregroundStarted = false
    private val mutableState = MutableStateFlow<State>(State.Idle)
    val state = mutableState.asStateFlow()
    inner class LocalBinder : Binder() { val service get() = this@InferenceService }
    private val binder = LocalBinder()

    override fun onBind(intent: Intent?): IBinder = binder
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = "local_inference"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, getString(R.string.inference_channel), NotificationManager.IMPORTANCE_LOW))
        startForeground(302, Notification.Builder(this, channel).setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.inference_notification)).setSmallIcon(android.R.drawable.ic_dialog_info).build())
        foregroundStarted = true
        return START_NOT_STICKY
    }

    /** Must be called from the main thread. Never accepts prompt content via an Intent. */
    fun submit(question: String, rows: List<EvidenceRow>, reviewedEvidence: Boolean) {
        check(Looper.myLooper() == Looper.getMainLooper())
        check(foregroundStarted) { "Inference requires a started foreground service" }
        if (job?.isActive == true) return
        val decision = InferencePolicy.route(question, rows, reviewedEvidence)
        if (decision !is InferenceDecision.Eligible) { mutableState.value = State.Blocked; return }
        job = scope.launch {
            try {
                mutableState.value = State.Loading
                val model = synchronized(lock) { session } ?: openVerifiedModel().also { loaded ->
                    synchronized(lock) {
                        if (shuttingDown || !isActive) { loaded.close(); throw CancellationException() }
                        session = loaded
                    }
                }
                ensureActive()
                mutableState.value = State.Generating
                // Raw output is deliberately discarded. Do not connect to UI without validating
                // grounding, policy, token boundaries and source labels on a real model.
                val completed = model.generate(decision.prompt.toByteArray(Charsets.UTF_8)) { _ -> }
                ensureActive()
                mutableState.value = if (completed) State.Completed else State.Cancelled
            } catch (_: CancellationException) {
                mutableState.value = State.Cancelled
            } catch (_: Exception) {
                mutableState.value = State.Failed
                closeSession()
            } catch (_: LinkageError) {
                mutableState.value = State.Failed
                closeSession()
            }
        }
    }

    private suspend fun openVerifiedModel(): LocalSession {
        val config = ModelConfig.fromBuild()
        check(config.isValid())
        val file = File(filesDir, "models/${config.sha256}.gguf")
        check(file.isFile && file.length() == config.sizeBytes)
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val bytes = ByteArray(64 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(bytes)
                if (count < 0) break
                digest.update(bytes, 0, count)
            }
        }
        check(digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) } == config.sha256)
        currentCoroutineContext().ensureActive()
        return LocalSession.open(file.absolutePath)
    }

    /** Cancellation closes the session; the next request will reload it. */
    fun cancelGeneration() {
        check(Looper.myLooper() == Looper.getMainLooper())
        job?.cancel()
        closeSession()
    }
    private fun closeSession() = synchronized(lock) { session?.cancel(); session?.close(); session = null }
    override fun onDestroy() {
        synchronized(lock) { shuttingDown = true }
        job?.cancel()
        closeSession()
        scope.cancel()
        super.onDestroy()
    }
}
