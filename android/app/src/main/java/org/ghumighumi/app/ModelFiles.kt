package org.ghumighumi.app

import kotlinx.coroutines.sync.Mutex
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Model download, verification and removal share one process-wide lease. */
internal object ModelFiles {
    const val WORK = "model-download"
    const val REMOVE_TAG = "model-remove"
    val mutex = Mutex()
    enum class Integrity { MISSING, INVALID, VERIFIED, UNREADABLE }

    fun installed(dir: File, config: ModelConfig) = File(dir, "${config.sha256}.gguf")
    fun partial(dir: File, config: ModelConfig) = File(dir, "${config.sha256}.partial")

    /** Hashing is a background operation. A match does not establish model safety. */
    fun verify(file: File, size: Long, expectedHash: String, checkCancelled: () -> Unit = {}): Integrity {
        try {
            if (!file.isFile) return Integrity.MISSING
            if (file.length() != size) return Integrity.INVALID
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val magic = ByteArray(4)
                if (input.read(magic) != 4 || !magic.contentEquals(byteArrayOf(0x47, 0x47, 0x55, 0x46))) return Integrity.INVALID
                digest.update(magic)
                val buffer = ByteArray(65536)
                while (true) {
                    checkCancelled()
                    val count = input.read(buffer)
                    if (count == -1) break
                    digest.update(buffer, 0, count)
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            return if (hash == expectedHash) Integrity.VERIFIED else Integrity.INVALID
        } catch (_: IOException) { return Integrity.UNREADABLE }
          catch (_: SecurityException) { return Integrity.UNREADABLE }
    }

    /** Only the configured files may be removed; never touch pins, packs or other model versions. */
    fun remove(dir: File, config: ModelConfig, generationEnabled: Boolean): Boolean {
        if (!config.isValid(ModelCatalog.MAX_SIZE) || generationEnabled) return false
        return listOf(installed(dir, config), partial(dir, config)).all { !it.exists() || it.delete() }
    }
}
