package org.ghumighumi.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedPinTest {
    @Test fun validatesUserAddedCoordinatesAndName() {
        val good = SavedPin("id", "My pin", 0.0, 0.0)
        assertTrue(good.valid())
        assertFalse(good.copy(latitude = 90.1).valid())
        assertFalse(good.copy(longitude = -180.1).valid())
        assertFalse(good.copy(latitude = Double.NaN).valid())
        assertFalse(good.copy(name = " ").valid())
        assertFalse(good.copy(name = "x".repeat(121)).valid())
        assertFalse(good.copy(id = "").valid())
    }
}
