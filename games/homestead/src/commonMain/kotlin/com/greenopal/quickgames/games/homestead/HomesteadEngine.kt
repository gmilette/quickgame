package com.greenopal.quickgames.games.homestead

import com.greenopal.quickgames.core.engine.EngineResult
import com.greenopal.quickgames.core.engine.EngineValidation
import com.greenopal.quickgames.core.engine.GameBot
import com.greenopal.quickgames.core.engine.GameDefinition
import com.greenopal.quickgames.core.engine.GameEngine
import com.greenopal.quickgames.core.engine.SeededRng
import com.greenopal.quickgames.core.model.GameStatus
import com.greenopal.quickgames.core.model.GameType
import com.greenopal.quickgames.core.model.PlayerRef

/**
 * Each submission is one action (build, buy, trade, choose, end turn). The same player stays
 * active until they end their turn. Dice, steals and card draws use the submission's own seed,
 * and the card deck is stored as counts, so there is no hidden order for a client to read.
 */
object HomesteadEngine : GameEngine {

    override fun activePlayer(stateJson: String, configJson: String): String = decode(stateJson).activePlayer()

    override fun validate(
        stateJson: String,
        submissionJson: String,
        playerId: String,
        configJson: String
    ): EngineValidation {
        val action = decodeAction(submissionJson)
            ?: return EngineValidation.Invalid(listOf("malformedSubmission"))
        val errors = Rules.errors(decode(stateJson), action, playerId)
        return if (errors.isEmpty()) EngineValidation.Valid else EngineValidation.Invalid(errors)
    }

    override fun apply(
        stateJson: String,
        submissionJson: String,
        playerId: String,
        seed: Long,
        configJson: String
    ): EngineResult {
        val action = HomesteadJson.json.decodeFromString<Action>(submissionJson)
        val next = Rules.apply(decode(stateJson), action, playerId, SeededRng(seed))
        return EngineResult(
            stateJson = HomesteadJson.json.encodeToString(next),
            logJson = null,
            status = if (next.winner != null) GameStatus.COMPLETE else GameStatus.ACTIVE,
            winnerUid = next.winner
        )
    }

    private fun decode(stateJson: String): HomesteadState = HomesteadJson.json.decodeFromString(stateJson)

    private fun decodeAction(submissionJson: String): Action? =
        runCatching { HomesteadJson.json.decodeFromString<Action>(submissionJson) }.getOrNull()
}

object HomesteadDefinition : GameDefinition {
    override val gameType = GameType.HOMESTEAD
    override val displayName = "Homestead"
    override val configVariants = Speed.variants
    override val engineVersion = 1
    override val turnDeadlineHours = Limits.TURN_DEADLINE_HOURS

    override fun configJson(variant: String): String = """{"variant":"$variant","rolls":${Speed.rolls(variant)}}"""

    override fun variantLabel(variant: String): String = Speed.label(variant)

    override val variantTitle = "Speed"

    override fun engine(): GameEngine = HomesteadEngine

    override fun initialStateJson(configJson: String, players: List<PlayerRef>, seed: Long): String {
        val order = players.sortedBy { it.playerIndex }.map { it.uid }
        val config = runCatching { HomesteadJson.json.decodeFromString<HomesteadConfig>(configJson) }.getOrNull()
        val state = HomesteadState(
            phase = Phase.SETUP,
            order = order,
            setupIndex = 0,
            active = order[0],
            turn = 0,
            hexes = BoardGen.generate(seed),
            buildings = emptyMap(),
            roads = emptyMap(),
            players = order.associateWith {
                PlayerState(hand = Res.all.associateWith { 0 }, raiders = 0, monuments = 0)
            },
            deck = Cards.deck,
            pending = null,
            longestRoadHolder = null,
            mostRaidersHolder = null,
            lastTurnEvents = emptyList(),
            events = emptyList(),
            winner = null,
            rollsPerTurn = Speed.rolls(config?.variant ?: Speed.NORMAL)
        )
        return HomesteadJson.json.encodeToString(state)
    }

    override fun bot(): GameBot = HomesteadPracticeBot
}

/** Plays from the public view, which in Homestead is the whole state (see [HomesteadBot]). */
private object HomesteadPracticeBot : GameBot {
    override fun turnJson(viewJson: String, uid: String, configJson: String): String {
        val state = HomesteadJson.json.decodeFromString<HomesteadState>(viewJson)
        return HomesteadJson.json.encodeToString(HomesteadBot.turn(state, uid))
    }
}
