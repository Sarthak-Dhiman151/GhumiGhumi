package org.ghumighumi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.Looper
import org.ghumighumi.llm.LocalSession
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CancellationException

/** Non-exported experimental host. Travel output is not exposed while the release gate is closed. */
internal class InferenceService : Service() {
    private val controller = GenerationController(::openVerifiedModel)
    val state get() = controller.state
    private var foregroundStarted = false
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

    /** Call only from the main thread. Blocked requests never load the model. */
    fun submit(question: String, rows: List<EvidenceRow>, reviewedEvidence: Boolean): Boolean {
        check(Looper.myLooper() == Looper.getMainLooper())
        check(foregroundStarted) { "Inference requires a started foreground service" }
        val decision = InferencePolicy.route(question, rows, reviewedEvidence)
        if (decision !is InferenceDecision.Eligible) return false
        return controller.submit(decision.prompt.toByteArray(Charsets.UTF_8))
    }

    private fun openVerifiedModel(stillCurrent: () -> Boolean): GenerationSession {
        val chosen = ModelSelection.selected(this)
        val config = chosen?.config ?: ModelConfig.fromBuild()
        check(config.isValid(if (chosen == null) 800_000_000L else ModelCatalog.MAX_SIZE))
        val file = File(filesDir, "models/${config.sha256}.gguf")
        check(file.isFile && file.length() == config.sizeBytes)
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val bytes = ByteArray(64 * 1024)
            while (true) {
                if (!stillCurrent()) throw CancellationException()
                val count = input.read(bytes)
                if (count < 0) break
                digest.update(bytes, 0, count)
            }
        }
        check(digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) } == config.sha256)
        if (!stillCurrent()) throw CancellationException()
        val native = LocalSession.open(file.absolutePath)
        return object : GenerationSession {
            override fun generate(prompt: ByteArray): Boolean = native.generate(prompt) { _ ->
                // Raw output is deliberately discarded until independent validation exists.
            }
            override fun cancel() = native.cancel()
            override fun close() = native.close()
        }
    }

    fun cancelGeneration() {
        check(Looper.myLooper() == Looper.getMainLooper())
        controller.cancel()
    }
    override fun onDestroy() {
        controller.close()
        super.onDestroy()
    }
}
