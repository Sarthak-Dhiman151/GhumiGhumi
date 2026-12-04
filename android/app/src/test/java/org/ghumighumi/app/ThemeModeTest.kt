package org.ghumighumi.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test fun explicitPreferenceOverridesSystem() {
        assertTrue(useDarkTheme("dark", false))
        assertTrue(useDarkTheme("dark", true))
        assertFalse(useDarkTheme("light", true))
        assertFalse(useDarkTheme("light", false))
    }
    @Test fun systemAndUnknownModesFollowSystem() {
        assertTrue(useDarkTheme("system", true))
        assertFalse(useDarkTheme("system", false))
        assertTrue(useDarkTheme("unknown", true))
        assertFalse(useDarkTheme("unknown", false))
    }
}
