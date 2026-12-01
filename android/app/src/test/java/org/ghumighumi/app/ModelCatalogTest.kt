package org.ghumighumi.app

import org.junit.Assert.*
import org.junit.Test

class ModelCatalogTest {
    @Test fun catalogHasThreeDistinctPinnedAndValidModels() {
        assertEquals(setOf("qwen", "gemma", "bharat"), ModelCatalog.models.map { it.id }.toSet())
        assertEquals(3, ModelCatalog.models.map { it.config.sha256 }.toSet().size)
        ModelCatalog.models.forEach { model ->
            assertTrue(model.config.isValid(ModelCatalog.MAX_SIZE))
            assertEquals(model, ModelCatalog.find(model.id))
        }
        assertNull(ModelCatalog.find("../qwen"))
        assertNull(ModelCatalog.find(null))
        assertTrue(ModelCatalog.find("bharat")!!.config.sizeBytes > 800_000_000L)
        assertFalse(ModelCatalog.find("bharat")!!.config.isValid())
    }
    @Test fun recommendationIsAnExplicitRamHeuristic() {
        assertEquals("gemma", ModelCatalog.recommend(0))
        assertEquals("gemma", ModelCatalog.recommend(4_999_999_999L))
        assertEquals("qwen", ModelCatalog.recommend(5_000_000_000L))
        assertEquals("qwen", ModelCatalog.recommend(7_999_999_999L))
        assertEquals("bharat", ModelCatalog.recommend(8_000_000_000L))
    }
}
