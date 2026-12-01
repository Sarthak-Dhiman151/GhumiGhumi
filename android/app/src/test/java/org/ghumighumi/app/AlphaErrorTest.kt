package org.ghumighumi.app

import org.junit.Assert.assertEquals
import org.junit.Test

class AlphaErrorTest {
    @Test fun classifiesKnownNativeFailuresWithoutShowingRawMessages() {
        assertEquals(AlphaFailure.CONTEXT, classifyAlphaError("Context exceeds token budget"))
        assertEquals(AlphaFailure.TEMPLATE, classifyAlphaError("Unsupported chat template"))
        assertEquals(AlphaFailure.MODEL_LOAD, classifyAlphaError("Model could not be loaded"))
        assertEquals(AlphaFailure.GENERATION, classifyAlphaError("arbitrary private input"))
    }
}
