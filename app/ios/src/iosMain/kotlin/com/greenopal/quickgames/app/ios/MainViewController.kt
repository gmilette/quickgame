package com.greenopal.quickgames.app.ios

import androidx.compose.ui.window.ComposeUIViewController
import com.greenopal.quickgames.core.engine.GameRegistry
import com.greenopal.quickgames.core.firebase.FirebaseClient
import com.greenopal.quickgames.core.ui.App
import com.greenopal.quickgames.core.ui.GameUiRegistry
import com.greenopal.quickgames.core.ui.NameStore
import com.greenopal.quickgames.core.ui.Settings
import com.greenopal.quickgames.games.homestead.HomesteadDefinition
import com.greenopal.quickgames.games.homestead.HomesteadUi
import com.greenopal.quickgames.games.spiceroad.SpiceRoadDefinition
import com.greenopal.quickgames.games.spiceroad.SpiceRoadUi
import com.greenopal.quickgames.games.squad.SquadDefinition
import com.greenopal.quickgames.games.squad.SquadUi
import com.greenopal.quickgames.games.rpg.RpgDefinition
import com.greenopal.quickgames.games.rpg.RpgUi
import com.greenopal.quickgames.games.rps.RpsDefinition
import com.greenopal.quickgames.games.rps.RpsUi
import com.greenopal.quickgames.games.tictactoe.TicTacToeDefinition
import com.greenopal.quickgames.games.tictactoe.TicTacToeUi
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController

fun mainViewController(): UIViewController {
    val registry = GameRegistry(
        listOf(TicTacToeDefinition, RpsDefinition, RpgDefinition, HomesteadDefinition, SpiceRoadDefinition, SquadDefinition)
    )
    val uiRegistry = GameUiRegistry(listOf(TicTacToeUi, RpsUi, RpgUi, HomesteadUi, SpiceRoadUi, SquadUi))
    val client = FirebaseClient.create(useEmulators = false, emulatorHost = "127.0.0.1")
    return ComposeUIViewController {
        App(registry, uiRegistry, client, nameStore = UserDefaultsNameStore, settings = UserDefaultsSettings)
    }
}

/** Keeps game settings in the app's user defaults, under a prefix of their own. */
private object UserDefaultsSettings : Settings {
    private const val PREFIX = "settings."

    override fun getBoolean(key: String, default: Boolean): Boolean {
        val defaults = NSUserDefaults.standardUserDefaults
        return if (defaults.objectForKey(PREFIX + key) == null) default else defaults.boolForKey(PREFIX + key)
    }

    override fun putBoolean(key: String, value: Boolean) {
        NSUserDefaults.standardUserDefaults.setBool(value, PREFIX + key)
    }
}

/** Keeps the player's display name in the app's user defaults. */
private object UserDefaultsNameStore : NameStore {
    private const val KEY = "displayName"

    override fun load(): String? = NSUserDefaults.standardUserDefaults.stringForKey(KEY)?.takeIf { it.isNotBlank() }

    override fun save(name: String) {
        NSUserDefaults.standardUserDefaults.setObject(name, KEY)
    }
}
