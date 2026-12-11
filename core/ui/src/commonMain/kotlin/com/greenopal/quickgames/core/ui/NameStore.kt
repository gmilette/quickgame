package com.greenopal.quickgames.core.ui

/**
 * Keeps the player's display name on the device, so the app can show it without waiting for the
 * server and keep it if the anonymous account is ever replaced. Each app supplies its own storage.
 */
interface NameStore {
    fun load(): String?
    fun save(name: String)

    /** Stores nothing; the name then only comes from the server. */
    object None : NameStore {
        override fun load(): String? = null
        override fun save(name: String) = Unit
    }
}
