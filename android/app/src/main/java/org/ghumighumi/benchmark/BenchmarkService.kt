// Copy the selected model locally and run inference in a foreground service.
package org.ghumighumi.benchmark

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Debug
import android.os.IBinder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.update
import org.ghumighumi.llm.NativeRunner
import java.io.File
import java.util.concurrent.atomic.AtomicLong

internal class BenchmarkService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = "benchmark"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW)
        )
        startForeground(1, android.app.Notification.Builder(this, channel)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.running))
            .setSmallIcon(android.R.drawable.stat_sys_download).build())
        if (running) return START_NOT_STICKY
        running = true
        BenchmarkState.state.value = Result(stage = Stage.RUNNING)
        scope.launch {
            val modelFile = File(cacheDir, "benchmark-model.gguf")
            val peak = AtomicLong(0)
            val sampler = launch {
                while (isActive) {
                    peak.updateAndGet { maxOf(it, Debug.getPss()) }
                    delay(100)
                }
            }
            try {
                val uri = requireNotNull(intent?.data)
                requireNotNull(contentResolver.openInputStream(uri)).use { input ->
                    modelFile.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= 800_000_000L)
                            output.write(buffer, 0, count)
                        }
                        require(total > 0)
                    }
                }
                val output = NativeRunner.run(modelFile.absolutePath) { text ->
                    BenchmarkState.state.update { current -> current.copy(answer = text.toString(Charsets.UTF_8)) }
                }.toString(Charsets.UTF_8)
                peak.updateAndGet { maxOf(it, Debug.getPss()) }
                BenchmarkState.state.value = parseBenchmark(output, peak.get())
            } catch (_: Exception) {
                BenchmarkState.state.value = Result(stage = Stage.ERROR)
            } catch (_: LinkageError) {
                BenchmarkState.state.value = Result(stage = Stage.ERROR)
            } finally {
                sampler.cancelAndJoin()
                modelFile.delete()
                running = false
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
