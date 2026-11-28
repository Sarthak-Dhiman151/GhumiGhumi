package org.ghumighumi.app

import android.content.Context
import java.util.Locale

internal object GuidePreferences {
    private const val STORE = "guide_settings"
    fun language(context: Context): String = context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getString("language", "system") ?: "system"
    fun theme(context: Context): String = context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getString("theme", "system") ?: "system"
    fun saveLanguage(context: Context, value: String) {
        require(value in listOf("system", "en", "hi", "hi-Latn"))
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putString("language", value).apply()
    }
    fun saveTheme(context: Context, value: String) {
        require(value in listOf("system", "light", "dark"))
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putString("theme", value).apply()
    }
    fun localized(context: Context): Context {
        val tag = language(context)
        if (tag == "system") return context
        val configuration = android.content.res.Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(configuration)
    }
}
