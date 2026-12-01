package org.ghumighumi.llm

/** Model-specific defaults for the pinned alpha catalogue. */
enum class InferenceProfile { DEFAULT, QWEN3, BHARAT }

/** Native llama.cpp session. After cancel(), discard the session and open a new one. */
class LocalSession private constructor(private val id: Long) : AutoCloseable {
    @Volatile private var closed = false

    /** Must run on a worker thread. Callback receives cumulative UTF-8 bytes, which may end mid-codepoint. */
    fun generate(prompt: ByteArray, callback: TokenCallback): Boolean {
        check(!closed) { "Session is closed" }
        require(prompt.isNotEmpty() && prompt.size <= 16384)
        return NativeSessions.nativeGenerate(id, prompt, callback)
    }
    fun cancel() { if (!closed) NativeSessions.nativeCancel(id) }
    override fun close() { closed = true; NativeSessions.nativeClose(id) }
    companion object {
        /** Loads a model on the caller's thread; never call from the UI thread. */
        fun open(modelPath: String, profile: InferenceProfile = InferenceProfile.DEFAULT): LocalSession =
            LocalSession(NativeSessions.nativeOpen(modelPath, profile.ordinal).also { check(it != 0L) })
    }
}

internal object NativeSessions {
    init { System.loadLibrary("ghumi_llm") }
    external fun nativeOpen(path: String, profile: Int): Long
    external fun nativeGenerate(id: Long, prompt: ByteArray, callback: TokenCallback): Boolean
    external fun nativeCancel(id: Long)
    external fun nativeClose(id: Long)
}
