package org.ghumighumi.app

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.CancellationException

/** Synthetic bytes only; these tests do not validate SQLite, pack provenance or Android storage. */
class RegionPackInstallerTest {
    @get:Rule val temporary = TemporaryFolder()
    private val old = "old installed pack".toByteArray()
    private val fresh = "synthetic candidate".toByteArray()
    private val area = RegionPackArea.KULLU_MANALI

    private fun candidate(data: ByteArray) = RegionPackCandidate(data.size.toLong(),
        MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it.toInt() and 255) })
    private fun input(data: ByteArray = fresh) = ByteArrayInputStream(data)
    private fun target(dir: File) = File(dir, area.fileName)
    private fun assertNoStages(dir: File) = assertTrue(dir.listFiles()!!.none { it.name.endsWith(".stage") })

    @Test fun validReplacementIsScopedAndCleansStage() {
        val dir = temporary.newFolder()
        target(dir).writeBytes(old)
        val other = File(dir, RegionPackArea.SHIMLA.fileName).apply { writeBytes(old) }
        val result = RegionPackInstaller(dir).install(area, candidate(fresh), { input() }, { file, checkedArea ->
            assertEquals(area, checkedArea)
            assertArrayEquals(fresh, file.readBytes())
            true
        })
        assertEquals(RegionPackInstallResult.INSTALLED, result)
        assertArrayEquals(fresh, target(dir).readBytes())
        assertArrayEquals(old, other.readBytes())
        assertNoStages(dir)
    }

    @Test fun invalidMetadataDoesNotReadOrTouchExistingPack() {
        val dir = temporary.newFolder()
        target(dir).writeBytes(old)
        var opened = false
        val result = RegionPackInstaller(dir).install(area, RegionPackCandidate(1, "invalid"),
            { opened = true; input() }, { _, _ -> true })
        assertEquals(RegionPackInstallResult.INVALID_METADATA, result)
        assertFalse(opened)
        assertArrayEquals(old, target(dir).readBytes())
        assertNoStages(dir)
        assertEquals(RegionPackInstallResult.INVALID_METADATA,
            RegionPackInstaller(dir).install(area, candidate(fresh).copy(sizeBytes = RegionPackInstaller.MAX_PACK_BYTES + 1),
                { input() }, { _, _ -> true }))
    }

    @Test fun truncatedExtraOrWrongHashNeverReplaceTheOldPack() {
        val dir = temporary.newFolder()
        target(dir).writeBytes(old)
        val installer = RegionPackInstaller(dir)
        for (data in listOf(fresh.dropLast(1).toByteArray(), fresh + byteArrayOf(1), ByteArray(fresh.size))) {
            assertEquals(RegionPackInstallResult.INVALID_CONTENT,
                installer.install(area, candidate(fresh), { input(data) }, { _, _ -> fail("validation must not run"); true }))
            assertArrayEquals(old, target(dir).readBytes())
            assertNoStages(dir)
        }
    }

    @Test fun validationFailureOrMutationNeverReplaceTheOldPack() {
        val dir = temporary.newFolder()
        target(dir).writeBytes(old)
        val installer = RegionPackInstaller(dir)
        assertEquals(RegionPackInstallResult.VALIDATION_FAILED,
            installer.install(area, candidate(fresh), { input() }, { _, _ -> false }))
        assertEquals(RegionPackInstallResult.INVALID_CONTENT,
            installer.install(area, candidate(fresh), { input() }, { file, _ -> file.writeBytes(ByteArray(fresh.size)); true }))
        assertArrayEquals(old, target(dir).readBytes())
        assertNoStages(dir)
    }

    @Test fun ioAndAtomicMoveFailuresPreserveOldPack() {
        val dir = temporary.newFolder()
        target(dir).writeBytes(old)
        val installer = RegionPackInstaller(dir)
        assertEquals(RegionPackInstallResult.STORAGE_ERROR,
            installer.install(area, candidate(fresh), { throw IOException("network/storage failure") }, { _, _ -> true }))
        val failingMove = RegionPackInstaller(dir) { _, _ -> throw IOException("atomic move unavailable") }
        assertEquals(RegionPackInstallResult.STORAGE_ERROR,
            failingMove.install(area, candidate(fresh), { input() }, { _, _ -> true }))
        assertArrayEquals(old, target(dir).readBytes())
        assertNoStages(dir)
    }

    @Test fun cancellationPropagatesAndCleansStage() {
        val dir = temporary.newFolder()
        target(dir).writeBytes(old)
        var checks = 0
        try {
            RegionPackInstaller(dir).install(area, candidate(fresh), { input() }, { _, _ -> true }, {
                if (++checks == 3) throw CancellationException("cancelled")
            })
            fail("Cancellation must propagate")
        } catch (_: CancellationException) {
            assertArrayEquals(old, target(dir).readBytes())
            assertNoStages(dir)
        }
    }
}
