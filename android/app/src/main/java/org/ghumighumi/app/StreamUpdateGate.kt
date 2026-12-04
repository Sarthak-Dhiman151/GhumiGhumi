package org.ghumighumi.app

/** Limit UI streaming updates; the service separately flushes the final cumulative text. */
internal class StreamUpdateGate(private val intervalMs: Long = 80L) {
    private var lastPublished: Long? = null
    fun shouldPublish(now: Long): Boolean {
        val previous = lastPublished
        if (previous == null || now < previous || now - previous >= intervalMs) {
            lastPublished = now
            return true
        }
        return false
    }
}
