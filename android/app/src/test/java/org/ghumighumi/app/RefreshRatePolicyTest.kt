package org.ghumighumi.app

import org.junit.Assert.assertEquals
import org.junit.Test

class RefreshRatePolicyTest {
    @Test fun prefersExactSixtyOrClosestSupportedRate() {
        assertEquals(60f, preferredSixtyHz(listOf(120f, 59.94f, 60f)), 0f)
        assertEquals(59.94f, preferredSixtyHz(listOf(90f, 59.94f)), 0f)
        assertEquals(60.2f, preferredSixtyHz(listOf(60.4f, 60.2f)), 0f)
    }
    @Test fun noCompatibleModeLeavesChoiceToSystem() {
        assertEquals(0f, preferredSixtyHz(emptyList()), 0f)
        assertEquals(0f, preferredSixtyHz(listOf(90f, 120f, Float.NaN, Float.POSITIVE_INFINITY, 0f)), 0f)
    }
}
