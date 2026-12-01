package org.ghumighumi.app

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VoiceArchiveExtractorTest {
    @get:Rule val temp = TemporaryFolder()
    private fun archive(vararg entries: TarArchiveEntry): File {
        val file = temp.newFile()
        TarArchiveOutputStream(BZip2CompressorOutputStream(file.outputStream())).use { out ->
            entries.forEach { entry -> out.putArchiveEntry(entry); if (entry.size > 0) out.write(ByteArray(entry.size.toInt())); out.closeArchiveEntry() }
        }
        return file
    }
    @Test fun extractsOnlyWithinExpectedDirectory() {
        val entry = TarArchiveEntry("${VoicePack.PIPER_ROOT}/tokens.txt").apply { size = 3 }
        val dir = temp.newFolder(); VoiceArchiveExtractor.extract(archive(entry), dir)
        assertEquals(3L, File(dir, "${VoicePack.PIPER_ROOT}/tokens.txt").length())
    }
    @Test fun rejectsTraversalDuplicateAndLinks() {
        val bad = listOf(
            listOf(TarArchiveEntry("${VoicePack.PIPER_ROOT}/../../outside")),
            listOf(TarArchiveEntry("other/outside")),
            listOf(TarArchiveEntry("${VoicePack.PIPER_ROOT}/same"), TarArchiveEntry("${VoicePack.PIPER_ROOT}/same")),
            listOf(TarArchiveEntry("${VoicePack.PIPER_ROOT}/link", '2'.code.toByte()).apply { linkName = "../../outside" }),
        )
        bad.forEach { entries ->
            try { VoiceArchiveExtractor.extract(archive(*entries.toTypedArray()), temp.newFolder()); fail("Unsafe archive accepted") }
            catch (_: SecurityException) { }
        }
        assertFalse(File(temp.root, "outside").exists())
    }
    @Test fun stopsExtractionWhenCancelled() {
        val entry = TarArchiveEntry("${VoicePack.PIPER_ROOT}/tokens.txt").apply { size = 5 }
        try { VoiceArchiveExtractor.extract(archive(entry), temp.newFolder()) { throw IllegalStateException("cancelled") }; fail("Cancellation ignored") }
        catch (_: IllegalStateException) { }
    }
}
