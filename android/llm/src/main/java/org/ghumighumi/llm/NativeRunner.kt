// Run the fixed benchmark prompt through the native llama.cpp bridge.
package org.ghumighumi.llm

fun interface TokenCallback {
    // Complete generated text so far, as UTF-8 bytes; may end mid-character.
    fun onText(text: ByteArray)
}

object NativeRunner {
    init { System.loadLibrary("ghumi_llm") }

    // UTF-8 bytes: first-token milliseconds, decode milliseconds and token count,
    // separated by tabs, followed by a newline and the generated text.
    external fun run(modelPath: String, callback: TokenCallback): ByteArray
}
