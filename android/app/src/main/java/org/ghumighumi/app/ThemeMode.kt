package org.ghumighumi.app

/** Unknown preferences safely follow the device's appearance. */
internal fun useDarkTheme(mode: String, systemDark: Boolean): Boolean = when (mode) {
    "light" -> false
    "dark" -> true
    else -> systemDark
}
