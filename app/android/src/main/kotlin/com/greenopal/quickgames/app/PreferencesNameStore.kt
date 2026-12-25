package com.greenopal.quickgames.app

import android.content.Context
import com.greenopal.quickgames.core.ui.NameStore

/** Keeps the player's display name in the app's shared preferences. */
class PreferencesNameStore(context: Context) : NameStore {
    private val prefs = context.getSharedPreferences("player", Context.MODE_PRIVATE)

    override fun load(): String? = prefs.getString(KEY, null)?.takeIf { it.isNotBlank() }

    override fun save(name: String) {
        prefs.edit().putString(KEY, name).apply()
    }

    private companion object {
        const val KEY = "displayName"
    }
}
