package org.ghumighumi.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatScrollTest {
    @Test fun onlyFollowsWhenLastItemIsAtBottom() {
        assertTrue(isAtLatest(3, 2, 500, 100, 600))
        assertTrue(isAtLatest(3, 2, -200, 800, 600))
        assertFalse(isAtLatest(3, 1, 100, 200, 600))
        assertFalse(isAtLatest(3, 2, 500, 200, 600))
        assertFalse(isAtLatest(0, 0, 0, 0, 600))
    }
}
