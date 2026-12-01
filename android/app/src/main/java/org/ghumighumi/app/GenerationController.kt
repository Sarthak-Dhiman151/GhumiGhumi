package org.ghumighumi.app

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A session port: native implementations must make cancel() thread-safe and non-blocking. */
internal interface GenerationSession : AutoCloseable {
    fun generate(prompt: ByteArray): Boolean
    fun cancel()
}

/**
 * One in-flight generation lease. Loads, generation and disposal run on a single worker.
 * Cancellation marks the lease stale immediately, but a new lease is rejected until the
 * worker really exits and has disposed of the cancelled session. No model output is exposed.
 */
internal class GenerationController(
    private val open: (stillCurrent: () -> Boolean) -> GenerationSession,
    private val executor: ExecutorService = Executors.newSingleThreadExecutor(),
) : AutoCloseable {
    enum class State { IDLE, LOADING, GENERATING, CANCELLING, COMPLETED, CANCELLED, FAILED }
    private val lock = Any()
    private val mutableState = MutableStateFlow(State.IDLE)
    val state = mutableState.asStateFlow()
    private var epoch = 0L
    private var busy = false
    private var closed = false
    private var session: GenerationSession? = null

    fun submit(prompt: ByteArray): Boolean = synchronized(lock) {
        if (closed || busy || prompt.isEmpty() || prompt.size > 16384) return false
        val input = prompt.copyOf()
        busy = true
        val run = ++epoch
        mutableState.value = State.LOADING
        executor.execute { run(run, input) }
        true
    }

    private fun current(run: Long): Boolean = synchronized(lock) { !closed && busy && epoch == run }

    private fun run(run: Long, prompt: ByteArray) {
        var success = false
        var failed = false
        try {
            var engine = synchronized(lock) { session }
            if (engine == null && current(run)) {
                val loaded = open { current(run) }
                synchronized(lock) {
                    if (!closed && epoch == run) { session = loaded; engine = loaded }
                }
                // Model load cannot always be interrupted; dispose any late result on the worker.
                if (engine == null) loaded.close()
            }
            synchronized(lock) {
                if (!closed && epoch == run && engine != null) mutableState.value = State.GENERATING
            }
            if (engine != null && current(run)) success = engine!!.generate(prompt)
        } catch (_: Exception) {
            failed = true
        } catch (_: LinkageError) {
            failed = true
        } finally {
            // Do not return a lease until native execution AND disposal have completed.
            var retained = false
            val dispose = synchronized(lock) {
                if (success && !closed && epoch == run) {
                    retained = true
                    // Mark the lease ended atomically with retaining a reusable session.
                    busy = false
                    mutableState.value = State.COMPLETED
                    null
                } else session.also { session = null }
            }
            if (!retained) {
                try { dispose?.close() } catch (_: Exception) { failed = true } catch (_: LinkageError) { failed = true }
                synchronized(lock) {
                    busy = false
                    if (!closed) mutableState.value = when {
                        epoch != run -> State.CANCELLED
                        failed -> State.FAILED
                        else -> State.CANCELLED
                    }
                }
            }
        }
    }

    fun cancel() {
        synchronized(lock) {
            if (!busy || closed || mutableState.value == State.CANCELLING) return
            epoch++
            mutableState.value = State.CANCELLING
            // This only sets an atomic abort flag; freeing the model happens on the worker.
            try { session?.cancel() } catch (_: Exception) { } catch (_: LinkageError) { }
        }
    }

    override fun close() = synchronized(lock) {
        if (closed) return
        closed = true
        epoch++
        try { session?.cancel() } catch (_: Exception) { } catch (_: LinkageError) { }
        // Queued after any in-flight work so native resources are never freed on the UI thread.
        executor.execute {
            val old = synchronized(lock) { session.also { session = null } }
            try { old?.close() } catch (_: Exception) { } catch (_: LinkageError) { }
        }
        executor.shutdown()
    }
}
