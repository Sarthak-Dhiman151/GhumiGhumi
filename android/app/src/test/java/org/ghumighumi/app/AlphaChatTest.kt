package org.ghumighumi.app

import org.junit.Assert.*
import org.junit.Test

class AlphaChatTest {
    private val model = ModelCatalog.find("qwen")!!
    @Test fun emergencyAndLiveQueriesNeverReachAlphaService() {
        val view = ChatViewModel(); var calls = 0
        assertNull(view.sendAlpha("accident on road", model, { _, _, _ -> calls++; true }))
        assertNull(view.sendAlpha("what is the weather", model, { _, _, _ -> calls++; true }))
        assertEquals(0, calls)
    }
    @Test fun streamedReplyIsAssociatedWithCorrectTurnAndVoiceWaitsForCompletion() {
        val view = ChatViewModel(); var spoken: String? = null
        val id = view.sendAlpha("hello", model, { _, _, _ -> true }) { spoken = it }!!
        view.applyAlpha(AlphaResult(id + 1, AlphaStage.COMPLETE, "wrong")); assertNull(spoken)
        view.applyAlpha(AlphaResult(id, AlphaStage.GENERATING, "hello")); assertNull(spoken)
        view.applyAlpha(AlphaResult(id, AlphaStage.COMPLETE, "hello there")); assertEquals("hello there", spoken)
        view.applyAlpha(AlphaResult(id, AlphaStage.GENERATING, "late")); assertEquals("hello there", view.turns.value.single().generated)
    }
    @Test fun cancelledVoiceDoesNotReceiveLateOutput() {
        val view = ChatViewModel(); var calls = 0
        val id = view.sendAlpha("hello", model, { _, _, _ -> true }) { calls++ }!!
        view.abandonVoice(id); view.applyAlpha(AlphaResult(id, AlphaStage.CANCELLED, "partial"))
        assertEquals(0, calls); assertEquals(AlphaStage.CANCELLED, view.turns.value.single().stage)
    }
    @Test fun promptContainsOnlyTwoBoundedCompletedTurns() {
        val history = (0..2).map { ChatTurn(it.toLong(), "q$it", ChatRouter.Decision.NO_DATA,
            modelName = "m", generated = "a$it", stage = AlphaStage.COMPLETE) }
        val prompt = AlphaPrompt.build("new", history)
        assertFalse(prompt.contains("q0")); assertTrue(prompt.contains("q1")); assertTrue(prompt.contains("q2"))
    }
    @Test fun utf8PartialCharactersAreNotShownAsReplacementCharacters() {
        val bytes = "नमस्ते".toByteArray(Charsets.UTF_8)
        assertFalse(decodeCompleteUtf8(bytes.copyOf(bytes.size - 1)).contains('\uFFFD'))
        assertEquals("नमस्ते", decodeCompleteUtf8(bytes))
    }
}
