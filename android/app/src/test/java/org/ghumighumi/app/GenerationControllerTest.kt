package org.ghumighumi.app

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class GenerationControllerTest {
    private fun await(latch: CountDownLatch) { assertTrue("timed out", latch.await(5, TimeUnit.SECONDS)) }
    private fun awaitState(controller: GenerationController, state: GenerationController.State) {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (controller.state.value != state && System.nanoTime() < end) Thread.yield()
        assertEquals(state, controller.state.value)
    }
    private class FakeSession : GenerationSession {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val cancelled = AtomicInteger()
        val generations = AtomicInteger()
        override fun generate(prompt: ByteArray): Boolean {
            generations.incrementAndGet(); started.countDown()
            check(release.await(5, TimeUnit.SECONDS))
            return true // Deliberately ignores cancellation: stale success must not win.
        }
        override fun cancel() { cancelled.incrementAndGet() }
        override fun close() { closed.countDown() }
    }
    @Test fun cancelHoldsLeaseUntilGenerationAndDisposalFinish() {
        val fake = FakeSession(); val controller = GenerationController({ fake })
        try {
            assertTrue(controller.submit("first".toByteArray())); await(fake.started)
            assertFalse(controller.submit("second".toByteArray()))
            controller.cancel(); assertEquals(GenerationController.State.CANCELLING, controller.state.value)
            assertFalse(controller.submit("second".toByteArray()))
            fake.release.countDown(); await(fake.closed); awaitState(controller, GenerationController.State.CANCELLED)
            assertEquals(1, fake.cancelled.get()); assertEquals(1, fake.generations.get())
        } finally { fake.release.countDown(); controller.close() }
    }
    @Test fun lateModelLoadIsDisposedAndNeverGenerated() {
        val entered = CountDownLatch(1); val release = CountDownLatch(1); val fake = FakeSession()
        val controller = GenerationController({ entered.countDown(); check(release.await(5, TimeUnit.SECONDS)); fake })
        try {
            assertTrue(controller.submit("hello".toByteArray())); await(entered)
            controller.cancel(); assertFalse(controller.submit("again".toByteArray()))
            release.countDown(); await(fake.closed); awaitState(controller, GenerationController.State.CANCELLED)
            assertEquals(0, fake.generations.get())
        } finally { release.countDown(); controller.close() }
    }
    @Test fun successfulSessionsAreReusedAndCloseOnWorker() {
        val fake = FakeSession(); fake.release.countDown(); val opens = AtomicInteger()
        val controller = GenerationController({ opens.incrementAndGet(); fake })
        try {
            assertTrue(controller.submit("one".toByteArray())); awaitState(controller, GenerationController.State.COMPLETED)
            assertTrue(controller.submit("two".toByteArray())); awaitState(controller, GenerationController.State.COMPLETED)
            assertEquals(1, opens.get()); assertEquals(2, fake.generations.get())
        } finally { controller.close() }
        await(fake.closed); assertFalse(controller.submit("three".toByteArray()))
    }
    @Test fun loadFailureReleasesLeaseWithoutExposingOutput() {
        val controller = GenerationController({ throw IllegalStateException("failed") })
        try {
            assertTrue(controller.submit("one".toByteArray())); awaitState(controller, GenerationController.State.FAILED)
            assertTrue(controller.submit("two".toByteArray())); awaitState(controller, GenerationController.State.FAILED)
        } finally { controller.close() }
    }
    @Test fun closeDuringLoadRejectsFutureRequestsAndDisposesLateSession() {
        val entered = CountDownLatch(1); val release = CountDownLatch(1); val fake = FakeSession()
        val controller = GenerationController({ entered.countDown(); check(release.await(5, TimeUnit.SECONDS)); fake })
        assertTrue(controller.submit("hello".toByteArray())); await(entered); controller.close()
        assertFalse(controller.submit("again".toByteArray())); release.countDown(); await(fake.closed)
        assertEquals(0, fake.generations.get())
    }
}
