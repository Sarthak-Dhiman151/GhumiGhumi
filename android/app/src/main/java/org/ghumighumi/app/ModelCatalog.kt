package org.ghumighumi.app

/** Immutable, public model metadata from the upstream Hugging Face Git LFS pointers. */
internal data class CatalogModel(val id: String, val title: String, val variant: String, val config: ModelConfig)

internal object ModelCatalog {
    const val INPUT_ID = "model_id"
    const val VERIFY_ONLY = "verify_only"
    const val TAG_PREFIX = "model-id-"
    const val MAX_SIZE = 1_200_000_000L
    val models = listOf(
        CatalogModel("qwen", "Qwen3 0.6B", "Q8_0", ModelConfig(
            "https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/resolve/23749fefcc72300e3a2ad315e1317431b06b590a/Qwen3-0.6B-Q8_0.gguf",
            "9465e63a22add5354d9bb4b99e90117043c7124007664907259bd16d043bb031", 639_446_688L)),
        CatalogModel("gemma", "Gemma 3 1B", "UD-IQ1_S", ModelConfig(
            "https://huggingface.co/unsloth/gemma-3-1b-it-GGUF/resolve/f0b45be0aac41bd6a100a4b5734cad5f67255bfb/gemma-3-1b-it-UD-IQ1_S.gguf",
            "a0b4a33ed15ce95d96919378cf35b396149c6611e16cd84353486cb50ca32a6f", 557_014_304L)),
        CatalogModel("bharat", "Bharat Tiny LLM", "Q4_K_M", ModelConfig(
            "https://huggingface.co/eulogik/Bharat-Tiny-LLM-GGUF/resolve/2cacaa68ad246932114e00bf2e9951a1cef752fd/bharat-tiny-llm-q4_k_m.gguf",
            "e5f2d5a048dc6dfde26d71bd9f4f3c9f24da245d6cd7b09a121e72bbb8c23e4b", 1_117_320_512L)),
    )
    fun find(id: String?): CatalogModel? = models.firstOrNull { it.id == id }
    fun tag(id: String) = TAG_PREFIX + id

    /** Unvalidated storage/RAM heuristic only, not a performance or compatibility guarantee. */
    fun recommend(totalRamBytes: Long): String = when {
        totalRamBytes <= 0L -> "gemma"
        totalRamBytes < 5_000_000_000L -> "gemma"
        totalRamBytes < 8_000_000_000L -> "qwen"
        else -> "bharat"
    }
}
