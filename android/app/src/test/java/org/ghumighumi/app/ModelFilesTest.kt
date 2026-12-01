package org.ghumighumi.app

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest

class ModelFilesTest {
    @get:Rule val temp = TemporaryFolder()
    private val config = ModelConfig("https://huggingface.co/owner/model/resolve/${"a".repeat(40)}/model.gguf", "b".repeat(64), 8)
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 255) }

    @Test fun verifyChecksHeaderLengthAndExactHash() {
        val file = temp.newFile(); val data = "GGUFtest".toByteArray(); file.writeBytes(data)
        assertEquals(ModelFiles.Integrity.VERIFIED, ModelFiles.verify(file, 8, hash(data)))
        assertEquals(ModelFiles.Integrity.INVALID, ModelFiles.verify(file, 9, hash(data)))
        assertEquals(ModelFiles.Integrity.INVALID, ModelFiles.verify(file, 8, "0".repeat(64)))
        file.writeText("NOPEtest")
        assertEquals(ModelFiles.Integrity.INVALID, ModelFiles.verify(file, 8, hash(data)))
        file.delete(); assertEquals(ModelFiles.Integrity.MISSING, ModelFiles.verify(file, 8, hash(data)))
    }
    @Test fun removalIsLimitedToConfiguredFilesAndBlockedIfGenerationEnabled() {
        val dir = temp.newFolder(); val model = ModelFiles.installed(dir, config); val partial = ModelFiles.partial(dir, config)
        model.writeText("old"); partial.writeText("partial"); val other = dir.resolve("other.gguf"); other.writeText("untouched")
        assertFalse(ModelFiles.remove(dir, config, true)); assertTrue(model.exists()); assertTrue(partial.exists())
        assertFalse(ModelFiles.remove(dir, config.copy(sha256 = "../oops"), false)); assertTrue(model.exists())
        assertTrue(ModelFiles.remove(dir, config, false)); assertFalse(model.exists()); assertFalse(partial.exists()); assertTrue(other.exists())
    }
    @Test fun verificationHonoursCancellation() {
        val file = temp.newFile(); file.writeText("GGUFtest")
        try { ModelFiles.verify(file, 8, hash(file.readBytes())) { throw IllegalStateException("cancelled") }; fail() }
        catch (_: IllegalStateException) { }
    }
}
