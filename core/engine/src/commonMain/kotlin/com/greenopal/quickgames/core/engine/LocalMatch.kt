package com.greenopal.quickgames.core.engine

import com.greenopal.quickgames.core.model.GameStatus
import com.greenopal.quickgames.core.model.PlayerRef
import kotlin.random.Random

/**
 * A game played entirely on the device, for single-player practice. It runs submissions through
 * the engine the same way the server does: validate, apply with the round's seed, then work out
 * whose turn it is.
 */
class LocalMatch(
    val definition: GameDefinition,
    val variant: String,
    players: List<Pair<String, String>>,
    random: Random = Random.Default
) {
    val configJson: String = definition.configJson(variant)
    val players: List<PlayerRef> = players.shuffled(random)
        .mapIndexed { index, (uid, name) -> PlayerRef(uid, name, index) }

    private val engine = definition.engine()
    private val turnSeed = random.nextLong() and 0xFFFFFFFFL

    var stateJson: String = definition.initialStateJson(configJson, this.players, random.nextLong() and 0xFFFFFFFFL)
        private set
    var round: Int = 0
        private set
    var status: GameStatus = GameStatus.ACTIVE
        private set
    var winnerUid: String? = null
        private set
    var activePlayerId: String? = engine.activePlayer(stateJson, configJson)
        private set

    /** What [uid] may see of the game. */
    fun viewFor(uid: String): String =
        definition.playerStateJson(stateJson, uid) ?: definition.publicStateJson(stateJson)

    /** Plays [uid]'s turn. Returns the engine's errors, or an empty list if the turn was applied. */
    fun submit(uid: String, payloadJson: String): List<String> {
        if (status != GameStatus.ACTIVE) return listOf("gameNotActive")
        if (uid != activePlayerId) return listOf("notActivePlayer")
        val validation = engine.validate(stateJson, payloadJson, uid, configJson)
        if (validation is EngineValidation.Invalid) return validation.errors

        val result = engine.apply(stateJson, payloadJson, uid, seedForRound(turnSeed, round), configJson)
        stateJson = result.stateJson
        status = result.status
        winnerUid = result.winnerUid
        activePlayerId = if (result.status == GameStatus.ACTIVE) engine.activePlayer(result.stateJson, configJson) else null
        round += 1
        return emptyList()
    }

    /**
     * Works out the bot's turn for [uid] without applying it, or null if the bot failed. It only
     * reads the state, so it can run off the main thread while nothing else submits.
     */
    fun botTurnJson(uid: String): String? {
        val bot = definition.bot() ?: error("${definition.displayName} has no bot")
        return runCatching { bot.turnJson(viewFor(uid), uid, configJson) }.getOrNull()
    }

    /**
     * Plays the bot's turn for [uid]. A bot that comes up with a turn the engine rejects resigns,
     * so a practice game can't get stuck. Returns false if the bot resigned.
     */
    fun playBot(uid: String, payloadJson: String? = botTurnJson(uid)): Boolean {
        if (status != GameStatus.ACTIVE) return false
        if (payloadJson != null && submit(uid, payloadJson).isEmpty()) return true
        resign(uid)
        return false
    }

    fun resign(uid: String) {
        if (status != GameStatus.ACTIVE) return
        status = GameStatus.FORFEITED
        winnerUid = players.firstOrNull { it.uid != uid }?.uid
        activePlayerId = null
        round += 1
    }
}
