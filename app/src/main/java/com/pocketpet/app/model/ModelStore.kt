package com.pocketpet.app.model

import android.content.Context

/** 记住用户选中的模型 id，下次打开仍用同一个。 */
class ModelStore(context: Context) {
    private val prefs = context.getSharedPreferences("pocketpet", Context.MODE_PRIVATE)

    fun selectedId(): String =
        prefs.getString(KEY, ModelCatalog.DEFAULT_ID) ?: ModelCatalog.DEFAULT_ID

    fun select(id: String) {
        prefs.edit().putString(KEY, id).apply()
    }

    fun current(): ModelProfile = ModelCatalog.find(selectedId())

    companion object {
        private const val KEY = "selected_model"
    }
}
