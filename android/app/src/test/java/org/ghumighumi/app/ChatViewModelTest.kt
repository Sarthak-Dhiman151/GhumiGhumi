package org.ghumighumi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatViewModelTest {
    @Test fun ignoresBlankQuestionsAndRoutesEmergencies() {
        val model = ChatViewModel()
        model.send("   ")
        assertTrue(model.turns.value.isEmpty())
        model.send(" accident on the road ")
        assertEquals("accident on the road", model.turns.value.single().question)
        assertEquals(ChatRouter.Decision.EMERGENCY, model.turns.value.single().decision)
    }
    @Test fun savesOnlyOneFlagForEachTurn() {
        val model = ChatViewModel()
        var count = 0
        model.send("where is a place")
        val id = model.turns.value.single().id
        model.flag(id) { count++ }
        model.flag(id) { count++ }
        model.flag(99) { count++ }
        assertEquals(1, count)
        assertTrue(model.turns.value.single().flagged)
    }
}
