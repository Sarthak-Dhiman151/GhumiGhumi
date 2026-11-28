package org.ghumighumi.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelConfigTest {
    private val valid = ModelConfig("https://huggingface.co/owner/model/resolve/${"a".repeat(40)}/model.gguf", "b".repeat(64), 720_000_000)
    @Test fun validPinnedModel() { assertTrue(valid.isValid()) }
    @Test fun rejectsUnpinnedUntrustedOversizedOrCredentialed() {
        listOf(valid.copy(url = valid.url.replace("https:", "http:")),
            valid.copy(url = valid.url.replace("huggingface.co", "evil.example")),
            valid.copy(url = valid.url.replace("a".repeat(40), "main")),
            valid.copy(url = valid.url + "?token=secret"),
            valid.copy(sha256 = ""), valid.copy(sizeBytes = 800_000_001), valid.copy(sizeBytes = 0)).forEach {
            assertFalse(it.isValid())
        }
    }
}
