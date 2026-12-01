package org.ghumighumi.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

/** SharedPreferences is written by WorkManager; subscribe so Chat updates without navigation. */
@Composable
internal fun rememberSelectedModel(): CatalogModel? {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(ModelSelection.STORE, Context.MODE_PRIVATE) }
    var selected by remember(prefs) { mutableStateOf(ModelSelection.selected(context)) }
    DisposableEffect(prefs, context) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ModelSelection.SELECTED) selected = ModelSelection.selected(context)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        selected = ModelSelection.selected(context)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return selected
}
