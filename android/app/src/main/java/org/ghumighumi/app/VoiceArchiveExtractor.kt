package org.ghumighumi.app

import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File
import java.io.IOException

/** Extract only bounded, regular files under the expected root; reject links and traversal. */
internal object VoiceArchiveExtractor {
    fun extract(archive: File, stage: File, checkCancelled: () -> Unit = {}) {
        var total = 0L; var entries = 0
        val prefix = stage.canonicalPath + File.separator
        TarArchiveInputStream(BZip2CompressorInputStream(archive.inputStream().buffered())).use { tar ->
            while (true) {
                checkCancelled()
                val entry = tar.nextTarEntry ?: break
                if (++entries > 5000 || entry.isSymbolicLink || entry.isLink || (!entry.isDirectory && !entry.isFile))
                    throw SecurityException("Unsafe archive entry")
                val name = entry.name.removePrefix("./")
                if (name != VoicePack.PIPER_ROOT && !name.startsWith(VoicePack.PIPER_ROOT + "/"))
                    throw SecurityException("Unexpected archive root")
                val dest = File(stage, name)
                if (!dest.canonicalPath.startsWith(prefix)) throw SecurityException("Unsafe archive path")
                if (entry.isDirectory) {
                    if (!dest.isDirectory && !dest.mkdirs()) throw IOException("Directory failed")
                    continue
                }
                if (entry.size < 0 || entry.size > 300_000_000L - total || dest.exists())
                    throw SecurityException("Unsafe archive size or duplicate")
                total += entry.size
                if (!dest.parentFile.isDirectory && !dest.parentFile.mkdirs()) throw IOException("Directory failed")
                dest.outputStream().buffered().use { output ->
                    val buffer = ByteArray(65536)
                    while (true) { checkCancelled(); val n = tar.read(buffer); if (n < 0) break; output.write(buffer, 0, n) }
                }
            }
        }
    }
}
