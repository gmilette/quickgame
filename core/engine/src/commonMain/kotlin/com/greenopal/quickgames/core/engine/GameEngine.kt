package com.greenopal.quickgames.core.engine

import com.greenopal.quickgames.core.model.GameStatus
import com.greenopal.quickgames.core.model.GameType
import com.greenopal.quickgames.core.model.PlayerRef

interface GameEngine {
    fun activePlayer(stateJson: String, configJson: String): String
    fun validate(stateJson: String, submissionJson: String, playerId: String, configJson: String): EngineValidation
    fun apply(stateJson: String, submissionJson: String, playerId: String, seed: Long, configJson: String): EngineResult
}

sealed interface EngineValidation {
    data object Valid : EngineValidation
    data class Invalid(val errors: List<String>) : EngineValidation
}

data class EngineResult(
    val stateJson: String,
    val logJson: String?,
    val status: GameStatus,
    val winnerUid: String?
)

interface GameDefinition {
    val gameType: GameType
    val displayName: String
    val configVariants: List<String>
    val engineVersion: Int
    val turnDeadlineHours: Int
    fun configJson(variant: String): String

    /** The variant chosen on the setup screen until the player picks another. */
    val defaultVariant: String get() = configVariants.first()

    /** How a variant is described on the setup screen, for games with more than one. */
    fun variantLabel(variant: String): String = variant

    /** How a variant is named beside the game's own name, where there is less room. */
    fun variantName(variant: String): String = variantLabel(variant)

    /** The heading for the variant choice on the setup screen, for games with more than one. */
    val variantTitle: String get() = "Mode"
    fun engine(): GameEngine
    fun initialStateJson(configJson: String, players: List<PlayerRef>, seed: Long): String
    fun publicStateJson(stateJson: String): String = stateJson

    /**
     * What one player may see of the state, for games with information hidden between players
     * (fog of war). Null means every player sees [publicStateJson]. When a game returns a view,
     * the server stores it where only that player can read it, and the client shows it in place
     * of the public state.
     */
    fun playerStateJson(stateJson: String, uid: String): String? = null

    /** A computer opponent for practice games, or null if this game has none. */
    fun bot(): GameBot? = null
}

/** Plays one side of a game on the device, for single-player practice. */
interface GameBot {
    /**
     * The bot's submission for its turn. [viewJson] is what the bot's player may see: their
     * [GameDefinition.playerStateJson], or the [GameDefinition.publicStateJson] when there is none.
     */
    fun turnJson(viewJson: String, uid: String, configJson: String): String
}

class GameRegistry(definitions: List<GameDefinition>) {
    val all: Map<GameType, GameDefinition> = definitions.associateBy { it.gameType }

    operator fun get(gameType: GameType): GameDefinition =
        all.getValue(gameType)

    fun byId(gameTypeId: String): GameDefinition? =
        GameType.fromIdOrNull(gameTypeId)?.let { all[it] }
}

fun seedForRound(baseSeed: Long, round: Int): Long =
    (baseSeed xor (round.toLong() * 0x9e3779b9L)) and 0xFFFFFFFFL
