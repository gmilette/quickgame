package com.greenopal.quickgames.app

import android.content.Context
import com.greenopal.quickgames.core.ui.Settings

/** Keeps game settings in the app's shared preferences. */
class PreferencesSettings(context: Context) : Settings {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }
}
