package org.ghumighumi.app

import java.net.URI

/** Release metadata supplied by the app developer, never by a user or remote response. */
internal data class ModelConfig(val url: String, val sha256: String, val sizeBytes: Long) {
    fun isValid(maxBytes: Long = 800_000_000L): Boolean = try {
        val uri = URI(url)
        uri.scheme == "https" && uri.host == "huggingface.co" && uri.port in listOf(-1, 443) &&
            uri.userInfo == null && uri.query == null && uri.fragment == null &&
            uri.path.matches(Regex("^/[^/]+/[^/]+/resolve/[0-9a-f]{40}/.+\\.gguf$")) &&
            sha256.matches(Regex("[0-9a-f]{64}")) && sizeBytes in 1..maxBytes
    } catch (_: Exception) { false }

    companion object {
        fun fromBuild() = ModelConfig(BuildConfig.MODEL_URL, BuildConfig.MODEL_SHA256, BuildConfig.MODEL_SIZE_BYTES)
    }
}
