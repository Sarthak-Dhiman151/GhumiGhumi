package org.ghumighumi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** User-started, resumable and checksum-verified voice asset installation. */
internal class VoicePackWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (VoicePack.ready(applicationContext)) return@withContext Result.success()
        val parent = File(applicationContext.filesDir, "voice")
        val scratch = File(parent, "download-v1")
        val stage = File(parent, "stage-v1")
        val target = VoicePack.dir(applicationContext)
        try {
            if (!scratch.isDirectory && !scratch.mkdirs()) throw IOException("Cannot create voice directory")
            setForeground(notification())
            var base = 0L
            for (asset in VoicePack.assets) {
                val file = File(scratch, asset.file)
                if (!verify(file, asset)) {
                    if (file.length() >= asset.size) file.delete()
                    transfer(asset, file, base)
                    if (!verify(file, asset)) { file.delete(); throw SecurityException("Asset checksum mismatch") }
                }
                base += asset.size
                setProgress(workDataOf("bytes" to base))
            }
            coroutineContext.ensureActive()
            if (target.exists()) throw IOException("Existing voice pack needs manual recovery")
            stage.deleteRecursively()
            if (!stage.mkdirs()) throw IOException("Cannot create staging directory")
            File(scratch, "asr.onnx").copyTo(File(stage, "asr.onnx"))
            File(scratch, "asr-tokens.txt").copyTo(File(stage, "asr-tokens.txt"))
            extract(File(scratch, "piper.tar.bz2"), stage)
            val root = File(stage, VoicePack.PIPER_ROOT)
            if (!File(root, "hi_IN-pratham-medium.onnx").isFile || !File(root, "tokens.txt").isFile ||
                !File(root, "espeak-ng-data").isDirectory) throw IOException("Incomplete Piper archive")
            coroutineContext.ensureActive()
            File(stage, "complete").writeText("v1\n")
            if (!stage.renameTo(target)) throw IOException("Voice install failed")
            scratch.deleteRecursively()
            Result.success()
        } catch (_: SecurityException) {
            stage.deleteRecursively(); Result.failure()
        } catch (_: IOException) {
            stage.deleteRecursively(); if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
    private fun notification(): ForegroundInfo {
        val channel = "voice_download"
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(channel, applicationContext.getString(R.string.voice_download_title), NotificationManager.IMPORTANCE_LOW))
        val note = Notification.Builder(applicationContext, channel).setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(applicationContext.getString(R.string.app_name))
            .setContentText(applicationContext.getString(R.string.voice_download_title)).setOngoing(true).build()
        return ForegroundInfo(213, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }
    private suspend fun verify(file: File, asset: VoicePack.Asset): Boolean {
        if (!file.isFile || file.length() != asset.size) return false
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { stream ->
            val buffer = ByteArray(65536)
            while (true) {
                coroutineContext.ensureActive()
                val count = stream.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) } == asset.hash
    }
    private suspend fun transfer(asset: VoicePack.Asset, file: File, base: Long) {
        var offset = file.length()
        if (offset > asset.size) { if (!file.delete()) throw IOException("Cannot reset partial"); offset = 0 }
        val conn = open(asset.url, offset)
        try {
            if (!DownloadResponsePolicy.acceptable(conn.getHeaderField("Content-Type"), conn.getHeaderField("Content-Encoding")))
                throw IOException("Unexpected response")
            if (offset > 0 && conn.responseCode == 200) offset = 0
            else if (offset > 0) {
                if (conn.responseCode != 206 || conn.getHeaderField("Content-Range") != "bytes $offset-${asset.size - 1}/${asset.size}") {
                    file.delete(); throw IOException("Invalid range")
                }
            } else if (conn.responseCode != 200) throw IOException("HTTP download failed")
            if (file.parentFile!!.usableSpace < asset.size - offset) throw IOException("Not enough storage")
            RandomAccessFile(file, "rw").use { out ->
                out.setLength(offset); out.seek(offset)
                conn.inputStream.use { input ->
                    val buf = ByteArray(65536); var written = offset; var previous = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buf); if (count < 0) break
                        written += count; if (written > asset.size) throw SecurityException("Oversized asset")
                        out.write(buf, 0, count)
                        if (written - previous >= 1_000_000) { setProgress(workDataOf("bytes" to base + written)); previous = written }
                    }
                    out.fd.sync(); if (written != asset.size) throw IOException("Incomplete asset")
                }
            }
        } finally { conn.disconnect() }
    }
    private fun open(url: String, offset: Long): HttpURLConnection {
        var uri = URI(url)
        repeat(6) {
            val host = uri.host?.lowercase() ?: throw SecurityException("Invalid host")
            if (uri.scheme != "https" || uri.userInfo != null || uri.port !in listOf(-1, 443) ||
                !(host == "github.com" || host == "release-assets.githubusercontent.com" ||
                    host == "huggingface.co" || host.endsWith(".huggingface.co") || host.endsWith(".hf.co")))
                throw SecurityException("Invalid redirect")
            val conn = uri.toURL().openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false; conn.connectTimeout = 20000; conn.readTimeout = 30000
            conn.setRequestProperty("Accept-Encoding", "identity")
            if (offset > 0) conn.setRequestProperty("Range", "bytes=$offset-")
            if (conn.responseCode in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location"); conn.disconnect()
                uri = uri.resolve(location ?: throw IOException("Missing redirect"))
            } else return conn
        }
        throw IOException("Too many redirects")
    }
    private suspend fun extract(archive: File, stage: File) {
        var total = 0L; var entries = 0
        val prefix = stage.canonicalPath + File.separator
        TarArchiveInputStream(BZip2CompressorInputStream(archive.inputStream().buffered())).use { tar ->
            while (true) {
                coroutineContext.ensureActive()
                val entry = tar.nextTarEntry ?: break
                if (++entries > 5000 || entry.isSymbolicLink || entry.isLink || (!entry.isDirectory && !entry.isFile))
                    throw SecurityException("Unsafe archive entry")
                val name = entry.name.removePrefix("./")
                if (name != VoicePack.PIPER_ROOT && !name.startsWith(VoicePack.PIPER_ROOT + "/")) throw SecurityException("Unexpected archive root")
                val dest = File(stage, name)
                if (!dest.canonicalPath.startsWith(prefix)) throw SecurityException("Unsafe archive path")
                if (entry.isDirectory) { if (!dest.isDirectory && !dest.mkdirs()) throw IOException("Directory failed"); continue }
                total += entry.size
                if (entry.size < 0 || total > 300_000_000L || dest.exists()) throw SecurityException("Unsafe archive size or duplicate")
                dest.parentFile?.mkdirs()
                dest.outputStream().buffered().use { output ->
                    val buffer = ByteArray(65536)
                    while (true) { coroutineContext.ensureActive(); val n = tar.read(buffer); if (n < 0) break; output.write(buffer, 0, n) }
                }
            }
        }
    }
}
