package org.ghumighumi.app

import android.os.Handler
import android.os.Looper

internal class AndroidVoiceTimer : VoiceTimer {
    private val handler = Handler(Looper.getMainLooper())
    override fun schedule(delayMs: Long, task: () -> Unit): () -> Unit {
        val runnable = Runnable { task() }
        handler.postDelayed(runnable, delayMs)
        return { handler.removeCallbacks(runnable) }
    }
}
