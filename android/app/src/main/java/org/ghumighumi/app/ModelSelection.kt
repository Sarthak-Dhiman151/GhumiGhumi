package org.ghumighumi.app

import android.content.Context

/** The saved ID is never trusted as a path or URL. */
internal object ModelSelection {
    private const val STORE = "model_selection"
    private const val SELECTED = "selected_id"
    fun selected(context: Context): CatalogModel? = ModelCatalog.find(
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getString(SELECTED, null))
    fun select(context: Context, model: CatalogModel) {
        require(ModelCatalog.find(model.id) == model)
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putString(SELECTED, model.id).apply()
    }
    fun clearIfSelected(context: Context, id: String) {
        val prefs = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        if (prefs.getString(SELECTED, null) == id) prefs.edit().remove(SELECTED).apply()
    }
}
