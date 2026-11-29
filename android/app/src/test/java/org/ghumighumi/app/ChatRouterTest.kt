package org.ghumighumi.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatRouterTest {
    @Test fun `emergency has priority over live facts`() {
        listOf("Accident and road status", "घायल और मौसम", "ghayal aur mausam").forEach {
            assertEquals(ChatRouter.Decision.EMERGENCY, ChatRouter.decide(it))
        }
    }
    @Test fun `live facts are never guessed`() {
        listOf("opening hours", "price", "मौसम", "permit", "mausam").forEach {
            assertEquals(ChatRouter.Decision.CHECK_ONLINE, ChatRouter.decide(it))
        }
    }
    @Test fun `all other questions refuse without verified rows`() {
        assertEquals(ChatRouter.Decision.NO_DATA, ChatRouter.decide("Tell me about a place"))
    }
}
