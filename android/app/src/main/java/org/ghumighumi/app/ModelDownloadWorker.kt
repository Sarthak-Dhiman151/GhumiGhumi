package org.ghumighumi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** A checksum-verified model is installed only after the download completes. */
class ModelDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        ModelFiles.mutex.withLock { downloadModel() }
    }
    private suspend fun downloadModel(): Result {
        val id = inputData.getString(ModelCatalog.INPUT_ID)
        // Null supports already-queued work from older versions; arbitrary IDs are rejected.
        val model = ModelCatalog.find(id)
        if (id != null && model == null) return Result.failure()
        val config = model?.config ?: ModelConfig.fromBuild()
        if (!config.isValid(if (model == null) 800_000_000L else ModelCatalog.MAX_SIZE)) return Result.failure()
        if (model != null && InferencePolicy.TRAVEL_GENERATION_ENABLED) return Result.failure()
        val dir = File(applicationContext.filesDir, "models")
        if (!dir.isDirectory && !dir.mkdirs()) return Result.failure()
        val final = File(dir, "${config.sha256}.gguf")
        val partial = File(dir, "${config.sha256}.partial")
        return try {
            setForeground(foregroundInfo())
            if (final.isFile && verified(final, config)) {
                coroutineContext.ensureActive()
                if (model != null) ModelSelection.select(applicationContext, model)
                return Result.success()
            }
            if (inputData.getBoolean(ModelCatalog.VERIFY_ONLY, false)) {
                if (model != null) ModelSelection.clearIfSelected(applicationContext, model.id)
                return Result.failure()
            }
            if (final.exists() && !final.delete()) return Result.failure()
            if (model != null) ModelSelection.clearIfSelected(applicationContext, model.id)
            if (partial.length() > config.sizeBytes && !partial.delete()) return Result.failure()
            if (dir.usableSpace < config.sizeBytes - partial.length()) return Result.failure()
            download(config, partial)
            if (!verified(partial, config)) {
                partial.delete()
                return Result.failure()
            }
            coroutineContext.ensureActive()
            if (!partial.renameTo(final)) return Result.failure()
            if (model != null) ModelSelection.select(applicationContext, model)
            Result.success()
        } catch (_: SecurityException) {
            Result.failure()
        } catch (_: IOException) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    private fun foregroundInfo(): ForegroundInfo {
        val channel = "model_download"
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(channel, applicationContext.getString(R.string.model_download_channel), NotificationManager.IMPORTANCE_LOW))
        val notification = Notification.Builder(applicationContext, channel)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(applicationContext.getString(R.string.app_name))
            .setContentText(applicationContext.getString(R.string.download_notification))
            .setOngoing(true).build()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(212, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(212, notification)
    }

    private suspend fun download(config: ModelConfig, partial: File) {
        var offset = partial.length()
        // A completed partial is verified by the caller; do not make a range request past EOF.
        if (offset == config.sizeBytes) return
        val connection = open(config.url, offset)
        try {
            if (!DownloadResponsePolicy.acceptable(connection.getHeaderField("Content-Type"),
                    connection.getHeaderField("Content-Encoding"))) {
                throw IOException("Unexpected model response")
            }
            if (offset > 0 && connection.responseCode == HttpURLConnection.HTTP_OK) {
                // Server ignored Range; replace the partial, never append a full response.
                offset = 0
            } else if (offset > 0) {
                val expected = "bytes $offset-${config.sizeBytes - 1}/${config.sizeBytes}"
                if (connection.responseCode != HttpURLConnection.HTTP_PARTIAL || connection.getHeaderField("Content-Range") != expected) {
                    partial.delete()
                    throw IOException("Invalid range response")
                }
            } else if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Download unavailable")
            }
            RandomAccessFile(partial, "rw").use { output ->
                output.setLength(offset)
                output.seek(offset)
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var written = offset
                    var lastUpdate = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count == -1) break
                        written += count
                        if (written > config.sizeBytes) { partial.delete(); throw IOException("Unexpected file size") }
                        output.write(buffer, 0, count)
                        if (written - lastUpdate >= 1_000_000L) {
                            setProgress(androidx.work.workDataOf("bytes" to written))
                            lastUpdate = written
                        }
                    }
                    output.fd.sync()
                    if (written != config.sizeBytes) throw IOException("Download interrupted")
                }
            }
        } finally { connection.disconnect() }
    }

    private fun open(url: String, offset: Long): HttpURLConnection {
        var uri = URI(url)
        repeat(6) {
            val host = uri.host?.lowercase() ?: throw IOException("Invalid host")
            if (uri.scheme != "https" || uri.userInfo != null || uri.port !in listOf(-1, 443) ||
                !(host == "huggingface.co" || host.endsWith(".huggingface.co") || host.endsWith(".hf.co"))) {
                throw SecurityException("Untrusted download redirect")
            }
            val connection = uri.toURL().openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (offset > 0) connection.setRequestProperty("Range", "bytes=$offset-")
            val code = connection.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                uri = uri.resolve(location ?: throw IOException("Missing redirect"))
            } else return connection
        }
        throw IOException("Too many redirects")
    }

    private suspend fun verified(file: File, config: ModelConfig): Boolean {
        if (file.length() != config.sizeBytes) return false
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val magic = ByteArray(4)
            if (input.read(magic) != 4 || !magic.contentEquals(byteArrayOf(0x47, 0x47, 0x55, 0x46))) return false
            digest.update(magic)
            val buffer = ByteArray(64 * 1024)
            while (true) {
                coroutineContext.ensureActive()
                val count = input.read(buffer)
                if (count == -1) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) } == config.sha256
    }
}
