package com.greenopal.quickgames.core.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Small preferences kept on the device across restarts, such as a game's AUTO tick box. Each app
 * supplies its own storage; games read it through [LocalSettings].
 */
interface Settings {
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)

    /** Remembers nothing; every setting reads as its default. */
    object None : Settings {
        override fun getBoolean(key: String, default: Boolean): Boolean = default
        override fun putBoolean(key: String, value: Boolean) = Unit
    }
}

/** The app's [Settings], provided by [App]. */
val LocalSettings = staticCompositionLocalOf<Settings> { Settings.None }
