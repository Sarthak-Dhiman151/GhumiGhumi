package org.ghumighumi.app

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Fixed IDs keep pack names out of filesystem paths. */
internal enum class RegionPackArea(val fileName: String, val label: String) {
    KULLU_MANALI("kullu-manali.sqlite", "Kullu-Manali"),
    SHIMLA("shimla.sqlite", "Shimla"),
    RISHIKESH("rishikesh.sqlite", "Rishikesh"),
}

/** Metadata must come from a trusted catalogue in the future; a checksum alone is not authentication. */
internal data class RegionPackCandidate(val sizeBytes: Long, val sha256: String)

internal enum class RegionPackInstallResult {
    INSTALLED, INVALID_METADATA, INVALID_CONTENT, VALIDATION_FAILED, STORAGE_ERROR
}

/**
 * Internal synthetic-pack staging prototype. Call on an IO thread with an app-private directory.
 * No UI or downloader uses this: provenance, complete validation, recovery and reader coordination
 * are unresolved. The validator's success does not establish human review, safety or licensing.
 */
internal class RegionPackInstaller(
    private val directory: File,
    private val moveAtomically: (File, File) -> Unit = { staged, target ->
        Files.move(staged.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    },
) {
    companion object {
        const val MAX_PACK_BYTES = 100_000_000L // Prototype cap, not a predicted pack size.
        private val sha256Pattern = Regex("[0-9a-f]{64}")
        // All installer instances in this process serialize replacements.
        private val lease = Any()
    }

    fun install(
        area: RegionPackArea,
        candidate: RegionPackCandidate,
        openSource: () -> InputStream,
        validate: (File, RegionPackArea) -> Boolean,
        checkCancelled: () -> Unit = {},
    ): RegionPackInstallResult = synchronized(lease) {
        if (candidate.sizeBytes !in 1..MAX_PACK_BYTES || !sha256Pattern.matches(candidate.sha256)) {
            return@synchronized RegionPackInstallResult.INVALID_METADATA
        }
        var staged: File? = null
        try {
            checkCancelled()
            if (!directory.isDirectory && !directory.mkdirs()) return@synchronized RegionPackInstallResult.STORAGE_ERROR
            val temporary = File.createTempFile(".pack-", ".stage", directory)
            staged = temporary
            val digest = MessageDigest.getInstance("SHA-256")
            var bytes = 0L
            openSource().buffered().use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        checkCancelled()
                        val count = input.read(buffer)
                        if (count == -1) break
                        if (count <= 0) throw IOException("Unexpected zero-length read")
                        if (count.toLong() > candidate.sizeBytes - bytes) return@synchronized RegionPackInstallResult.INVALID_CONTENT
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        bytes += count
                    }
                    output.fd.sync()
                }
            }
            val actualHash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            if (bytes != candidate.sizeBytes || actualHash != candidate.sha256) return@synchronized RegionPackInstallResult.INVALID_CONTENT
            checkCancelled()
            if (!validate(temporary, area)) return@synchronized RegionPackInstallResult.VALIDATION_FAILED
            // A validator must not change the bytes that were checked. Verify again before publishing.
            if (temporary.length() != candidate.sizeBytes) return@synchronized RegionPackInstallResult.INVALID_CONTENT
            val afterValidation = MessageDigest.getInstance("SHA-256")
            temporary.inputStream().buffered().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    checkCancelled()
                    val count = input.read(buffer)
                    if (count == -1) break
                    if (count <= 0) throw IOException("Unexpected zero-length read")
                    afterValidation.update(buffer, 0, count)
                }
            }
            if (afterValidation.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) } != candidate.sha256) {
                return@synchronized RegionPackInstallResult.INVALID_CONTENT
            }
            checkCancelled()
            // Atomic replacement requires the stage and target to share a filesystem; do not fall back
            // to a non-atomic copy if the filesystem does not support it.
            moveAtomically(temporary, File(directory, area.fileName))
            RegionPackInstallResult.INSTALLED
        } catch (_: IOException) {
            RegionPackInstallResult.STORAGE_ERROR
        } catch (_: SecurityException) {
            RegionPackInstallResult.STORAGE_ERROR
        } finally {
            staged?.delete()
        }
    }
}
