package org.ghumighumi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.withLock
import org.ghumighumi.llm.LocalSession
import java.io.File

internal enum class ProbeStage { IDLE, RUNNING, CANCELLING, PASSED, FAILED, CANCELLED }
internal data class ProbeResult(val stage: ProbeStage = ProbeStage.IDLE, val modelId: String? = null)
internal object ModelProbeState {
    val mutable = MutableStateFlow(ProbeResult())
    val state = mutable.asStateFlow()
}

/** Executes only a fixed non-travel prompt; raw output is never exposed as a guide answer. */
internal class ModelProbeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var session: LocalSession? = null
    private var job: Job? = null
    private var busy = false
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == CANCEL) {
            if (job?.isActive == true) {
                ModelProbeState.mutable.value = ModelProbeState.mutable.value.copy(stage = ProbeStage.CANCELLING)
                session?.cancel()
                job?.cancel()
            }
            return START_NOT_STICKY
        }
        if (busy) return START_NOT_STICKY
        busy = true
        val channel = "model_probe"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, getString(R.string.model_probe_title), NotificationManager.IMPORTANCE_LOW))
        startForeground(303, Notification.Builder(this, channel).setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.model_probe_running)).setSmallIcon(android.R.drawable.ic_dialog_info).build())
        val id = intent?.getStringExtra(ModelCatalog.INPUT_ID)
        ModelProbeState.mutable.value = ProbeResult(ProbeStage.RUNNING, id)
        job = scope.launch {
            try {
                ModelFiles.mutex.withLock {
                    val model = ModelCatalog.find(id) ?: error("Unknown model")
                    check(ModelSelection.selected(applicationContext)?.id == model.id)
                    val file = ModelFiles.installed(File(filesDir, "models"), model.config)
                    val current = currentCoroutineContext()
                    check(ModelFiles.verify(file, model.config.sizeBytes, model.config.sha256) { current.ensureActive() } == ModelFiles.Integrity.VERIFIED)
                    current.ensureActive()
                    val opened = LocalSession.open(file.absolutePath)
                    try {
                        session = opened
                        current.ensureActive()
                        var gotText = false
                        val ok = opened.generate("Say hello in one sentence. Do not provide advice.".toByteArray(Charsets.UTF_8)) { bytes ->
                            if (bytes.isNotEmpty()) gotText = true
                        }
                        current.ensureActive()
                        check(ok && gotText)
                    } finally { session = null; opened.close() }
                }
                ModelProbeState.mutable.value = ProbeResult(ProbeStage.PASSED, id)
            } catch (_: CancellationException) {
                ModelProbeState.mutable.value = ProbeResult(ProbeStage.CANCELLED, id)
            } catch (_: Exception) {
                ModelProbeState.mutable.value = ProbeResult(ProbeStage.FAILED, id)
            } catch (_: LinkageError) {
                ModelProbeState.mutable.value = ProbeResult(ProbeStage.FAILED, id)
            } finally {
                withContext(NonCancellable + Dispatchers.Main) { busy = false; stopSelf() }
            }
        }
        return START_NOT_STICKY
    }
    override fun onDestroy() { session?.cancel(); job?.cancel(); scope.cancel(); super.onDestroy() }
    companion object { const val CANCEL = "org.ghumighumi.app.CANCEL_MODEL_PROBE" }
}
