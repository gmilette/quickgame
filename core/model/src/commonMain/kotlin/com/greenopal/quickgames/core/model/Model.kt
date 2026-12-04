package com.greenopal.quickgames.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class GameType(val id: String, val legacyIds: List<String> = emptyList()) {
    @SerialName("tictactoe") TIC_TAC_TOE("tictactoe"),
    @SerialName("rps") ROCK_PAPER_SCISSORS("rps"),
    @SerialName("miniRpg") MINI_RPG("miniRpg"),
    @SerialName("homestead") HOMESTEAD("homestead", legacyIds = listOf("hexstead")),
    @SerialName("riskLite") RISK_LITE("riskLite"),
    @SerialName("quickWw2") QUICK_WW2("quickWw2"),
    @SerialName("spiceRoad") SPICE_ROAD("spiceRoad"),
    @SerialName("squad") SQUAD("squad");

    companion object {
        fun fromId(id: String): GameType = fromIdOrNull(id) ?: throw NoSuchElementException("unknown game type $id")
        fun fromIdOrNull(id: String): GameType? = entries.firstOrNull { it.id == id || id in it.legacyIds }
    }
}

data class OpenGame(
    val id: String,
    val gameType: GameType,
    val variant: String,
    val hostUid: String,
    val hostName: String,
    val guestUid: String?,
    val createdAtMillis: Long?
)

@Serializable
data class PlayerRef(
    val uid: String,
    val displayName: String,
    val playerIndex: Int
)

@Serializable
enum class GameStatus(val id: String) {
    @SerialName("active") ACTIVE("active"),
    @SerialName("complete") COMPLETE("complete"),
    @SerialName("forfeited") FORFEITED("forfeited");

    companion object {
        fun fromId(id: String): GameStatus = entries.first { it.id == id }
    }
}

@Serializable
data class MatchResult(
    val status: GameStatus,
    val winnerUid: String?
)
