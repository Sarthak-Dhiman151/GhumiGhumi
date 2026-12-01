package org.ghumighumi.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class VoicePhase { IDLE, LISTENING, THINKING, SPEAKING, UNAVAILABLE, PERMISSION_DENIED, ERROR, FINISHED }
internal enum class VoiceInputError { NO_SPEECH, UNAVAILABLE, PERMISSION_DENIED, OTHER }
internal data class VoiceReply(val text: String, val endSession: Boolean = false)

internal interface VoiceInput {
    fun listen(languageTag: String, onResult: (String) -> Unit, onError: (VoiceInputError) -> Unit)
    fun stop()
    fun close() { stop() }
}
internal interface VoiceOutput {
    fun speak(text: String, languageTag: String, onDone: () -> Unit, onError: () -> Unit)
    fun stop()
    fun close() { stop() }
}
internal fun interface VoiceTimer {
    /** Returns a cancellation function; callbacks run on the same thread as the coordinator. */
    fun schedule(delayMs: Long, task: () -> Unit): () -> Unit
}

/** Bounded half-duplex voice turns: never listen while a response is being spoken. */
internal class VoiceCoordinator(
    private val input: VoiceInput,
    private val output: VoiceOutput,
    private val timer: VoiceTimer,
    private val respond: (String, (VoiceReply?) -> Unit) -> (() -> Unit),
) {
    private val mutablePhase = MutableStateFlow(VoicePhase.IDLE)
    val phase = mutablePhase.asStateFlow()
    private var generation = 0L
    private var active = false
    private var operation = 0L
    private var turns = 0
    private var silenceCount = 0
    private var language = "en-IN"
    private var cancelRestart: (() -> Unit)? = null
    private var cancelDeadline: (() -> Unit)? = null
    private var cancelResponse: (() -> Unit)? = null

    fun start(languageTag: String) {
        if (active) return
        stopResources()
        active = true
        turns = 0
        silenceCount = 0
        language = languageTag
        val session = ++generation
        cancelDeadline = timer.schedule(SESSION_LIMIT_MS) {
            if (current(session)) finish(VoicePhase.FINISHED)
        }
        listen(session)
    }

    fun stop() { finish(VoicePhase.IDLE) }
    fun permissionDenied() { finish(VoicePhase.PERMISSION_DENIED) }
    fun unavailable() { finish(VoicePhase.UNAVAILABLE) }
    fun close() { finish(VoicePhase.IDLE); input.close(); output.close() }

    private fun listen(session: Long) {
        if (!current(session)) return
        mutablePhase.value = VoicePhase.LISTENING
        val request = ++operation
        try { input.listen(language, onResult = result@{ raw ->
            if (!current(session) || operation != request || mutablePhase.value != VoicePhase.LISTENING) return@result
            val text = raw.trim().take(2000)
            if (text.isBlank()) { onInputError(session, request, VoiceInputError.NO_SPEECH); return@result }
            silenceCount = 0
            turns++
            mutablePhase.value = VoicePhase.THINKING
            input.stop()
            try {
                val cancel = respond(text, reply@{ reply ->
                    if (!current(session) || operation != request || mutablePhase.value != VoicePhase.THINKING) return@reply
                    cancelResponse = null
                    if (reply == null || reply.text.isBlank()) { finish(VoicePhase.ERROR); return@reply }
                    mutablePhase.value = VoicePhase.SPEAKING
                    try { output.speak(reply.text, language, onDone = done@{
                        if (!current(session) || operation != request || mutablePhase.value != VoicePhase.SPEAKING) return@done
                        output.stop()
                        if (reply.endSession || turns >= MAX_TURNS) finish(VoicePhase.FINISHED)
                        else scheduleListen(session)
                    }, onError = { if (current(session) && operation == request && mutablePhase.value == VoicePhase.SPEAKING) finish(VoicePhase.UNAVAILABLE) })
                    } catch (_: Exception) { finish(VoicePhase.UNAVAILABLE) }
                })
                if (current(session) && operation == request && mutablePhase.value == VoicePhase.THINKING) cancelResponse = cancel
                else if (!current(session)) cancel()
            } catch (_: Exception) { finish(VoicePhase.ERROR) }
        }, onError = { error -> onInputError(session, request, error) })
        } catch (_: Exception) { finish(VoicePhase.UNAVAILABLE) }
    }

    private fun onInputError(session: Long, request: Long, error: VoiceInputError) {
        if (!current(session) || operation != request || mutablePhase.value != VoicePhase.LISTENING) return
        mutablePhase.value = VoicePhase.THINKING
        input.stop()
        when (error) {
            VoiceInputError.NO_SPEECH -> if (++silenceCount < MAX_SILENCES) scheduleListen(session) else finish(VoicePhase.FINISHED)
            VoiceInputError.UNAVAILABLE -> finish(VoicePhase.UNAVAILABLE)
            VoiceInputError.PERMISSION_DENIED -> finish(VoicePhase.PERMISSION_DENIED)
            VoiceInputError.OTHER -> finish(VoicePhase.ERROR)
        }
    }

    private fun scheduleListen(session: Long) {
        // Leave a short gap after speech output to reduce feedback and avoid a tight retry loop.
        mutablePhase.value = VoicePhase.THINKING
        cancelRestart?.invoke()
        cancelRestart = timer.schedule(RESTART_DELAY_MS) { listen(session) }
    }
    private fun current(session: Long) = active && generation == session
    private fun finish(phase: VoicePhase) {
        active = false
        generation++
        stopResources()
        mutablePhase.value = phase
    }
    private fun stopResources() {
        cancelRestart?.invoke(); cancelRestart = null
        cancelDeadline?.invoke(); cancelDeadline = null
        cancelResponse?.invoke(); cancelResponse = null
        input.stop()
        output.stop()
    }
    companion object {
        const val MAX_TURNS = 8
        const val MAX_SILENCES = 3
        const val RESTART_DELAY_MS = 500L
        const val SESSION_LIMIT_MS = 180_000L
    }
}
