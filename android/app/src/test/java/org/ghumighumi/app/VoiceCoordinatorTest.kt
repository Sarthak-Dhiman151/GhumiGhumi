package org.ghumighumi.app

import org.junit.Assert.*
import org.junit.Test

class VoiceCoordinatorTest {
    private class FakeInput : VoiceInput {
        var listening = false
        var result: ((String) -> Unit)? = null
        var error: ((VoiceInputError) -> Unit)? = null
        var starts = 0
        override fun listen(languageTag: String, onResult: (String) -> Unit, onError: (VoiceInputError) -> Unit) {
            listening = true; starts++; result = onResult; error = onError
        }
        override fun stop() { listening = false }
    }
    private class FakeOutput : VoiceOutput {
        var speaking = false
        var done: (() -> Unit)? = null
        override fun speak(text: String, languageTag: String, onDone: () -> Unit, onError: () -> Unit) {
            speaking = true; done = onDone
        }
        override fun stop() { speaking = false }
    }
    private class FakeTimer : VoiceTimer {
        data class Item(val delay: Long, val task: () -> Unit, var cancelled: Boolean = false)
        val events = mutableListOf<Item>()
        override fun schedule(delayMs: Long, task: () -> Unit): () -> Unit {
            val item = Item(delayMs, task); events.add(item); return { item.cancelled = true }
        }
        fun run(delay: Long) { events.first { it.delay == delay && !it.cancelled }.also { it.cancelled = true }.task() }
    }
    private class Fixture {
        val input = FakeInput(); val output = FakeOutput(); val timer = FakeTimer()
        val coordinator = VoiceCoordinator(input, output, timer) { text, done ->
            done(VoiceReply("fixed response", text == "emergency")); {}
        }
    }
    @Test fun listeningStopsBeforeSpeakingAndResumesOnlyAfterOutput() {
        val f = Fixture(); f.coordinator.start("en-IN"); assertTrue(f.input.listening)
        f.input.result!!("hello"); assertFalse(f.input.listening); assertTrue(f.output.speaking)
        assertEquals(VoicePhase.SPEAKING, f.coordinator.phase.value)
        f.output.done!!(); assertEquals(1, f.input.starts)
        f.timer.run(VoiceCoordinator.RESTART_DELAY_MS); assertEquals(2, f.input.starts)
    }
    @Test fun stopIgnoresLateCallbacks() {
        val f = Fixture(); f.coordinator.start("en-IN"); val late = f.input.result!!
        f.coordinator.stop(); late("hello"); assertFalse(f.output.speaking)
        assertEquals(VoicePhase.IDLE, f.coordinator.phase.value)
    }
    @Test fun emergencyEndsSessionAfterFixedReply() {
        val f = Fixture(); f.coordinator.start("en-IN"); f.input.result!!("emergency"); f.output.done!!()
        assertEquals(VoicePhase.FINISHED, f.coordinator.phase.value); assertFalse(f.input.listening)
    }
    @Test fun repeatedSilenceAndDeadlineStopTheSession() {
        val f = Fixture(); f.coordinator.start("en-IN")
        repeat(2) { f.input.error!!(VoiceInputError.NO_SPEECH); f.timer.run(VoiceCoordinator.RESTART_DELAY_MS) }
        f.input.error!!(VoiceInputError.NO_SPEECH); assertEquals(VoicePhase.FINISHED, f.coordinator.phase.value)
        f.coordinator.start("en-IN"); f.timer.run(VoiceCoordinator.SESSION_LIMIT_MS)
        assertEquals(VoicePhase.FINISHED, f.coordinator.phase.value); assertFalse(f.input.listening)
    }
    @Test fun errorsNeverFallBackToACloudRecognizer() {
        val f = Fixture(); f.coordinator.start("hi-IN"); f.input.error!!(VoiceInputError.UNAVAILABLE)
        assertEquals(VoicePhase.UNAVAILABLE, f.coordinator.phase.value); assertEquals(1, f.input.starts)
    }
    @Test fun staleCallbacksFromAnEarlierTurnCannotStartOrStopAnother() {
        val f = Fixture(); f.coordinator.start("en-IN")
        val oldResult = f.input.result!!
        oldResult("hello"); val oldDone = f.output.done!!; oldDone()
        f.timer.run(VoiceCoordinator.RESTART_DELAY_MS)
        oldResult("stale"); assertTrue(f.input.listening)
        f.input.result!!("new question"); oldDone()
        assertEquals(VoicePhase.SPEAKING, f.coordinator.phase.value)
    }
    @Test fun stopsAfterEightTurns() {
        val f = Fixture(); f.coordinator.start("en-IN")
        repeat(VoiceCoordinator.MAX_TURNS) { i ->
            f.input.result!!("hello"); f.output.done!!()
            if (i < VoiceCoordinator.MAX_TURNS - 1) f.timer.run(VoiceCoordinator.RESTART_DELAY_MS)
        }
        assertEquals(VoicePhase.FINISHED, f.coordinator.phase.value)
        assertFalse(f.input.listening)
    }
    @Test fun asyncResponseWaitsAndStopCancelsAndRejectsLateReply() {
        val input = FakeInput(); val output = FakeOutput(); val timer = FakeTimer()
        var completion: ((VoiceReply?) -> Unit)? = null
        var cancelled = false
        val coordinator = VoiceCoordinator(input, output, timer) { _, done -> completion = done; { cancelled = true } }
        coordinator.start("hi-IN"); input.result!!("hello")
        assertEquals(VoicePhase.THINKING, coordinator.phase.value); assertFalse(output.speaking)
        coordinator.stop(); assertTrue(cancelled)
        completion!!(VoiceReply("late")); assertFalse(output.speaking)
        assertEquals(VoicePhase.IDLE, coordinator.phase.value)
    }
    @Test fun asyncResponseSpeaksOnlyAfterCompletion() {
        val input = FakeInput(); val output = FakeOutput(); val timer = FakeTimer()
        var completion: ((VoiceReply?) -> Unit)? = null
        val coordinator = VoiceCoordinator(input, output, timer) { _, done -> completion = done; {} }
        coordinator.start("hi-IN"); input.result!!("hello")
        assertFalse(input.listening); assertFalse(output.speaking)
        completion!!(VoiceReply("answer")); assertTrue(output.speaking)
        assertEquals(VoicePhase.SPEAKING, coordinator.phase.value)
    }
    @Test fun permissionDenialStopsBothDevices() {
        val f = Fixture(); f.coordinator.start("en-IN"); f.coordinator.permissionDenied()
        assertEquals(VoicePhase.PERMISSION_DENIED, f.coordinator.phase.value)
        assertFalse(f.input.listening); assertFalse(f.output.speaking)
    }
}
