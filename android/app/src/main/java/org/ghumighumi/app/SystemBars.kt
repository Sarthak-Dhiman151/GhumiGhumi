package org.ghumighumi.app

import android.view.Window
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat

/** Keep Android's status and navigation icons legible in the chosen app theme. */
@Composable
internal fun GuideSystemBars(window: Window, dark: Boolean) {
    val background = MaterialTheme.colorScheme.background.toArgb()
    SideEffect {
        @Suppress("DEPRECATION")
        window.statusBarColor = background
        @Suppress("DEPRECATION")
        window.navigationBarColor = background
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
