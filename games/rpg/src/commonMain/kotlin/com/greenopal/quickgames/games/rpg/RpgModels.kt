package com.greenopal.quickgames.games.rpg

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Item(
    val archetype: String,
    val tier: Int
)

@Serializable
data class Hero(
    val level: Int,
    val xp: Int,
    val hp: Int,
    val maxHp: Int,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val boons: List<String>,
    val weapon: Item?,
    val armor: Item?,
    val charm: Item?,
    val herbs: Int,
    val pendingOffers: List<List<String>>,
    val pendingLoot: Item?
) {
    fun itemIn(slot: String): Item? = when (slot) {
        RpgContent.WEAPON -> weapon
        RpgContent.ARMOR -> armor
        else -> charm
    }

    fun withItem(slot: String, item: Item?): Hero = when (slot) {
        RpgContent.WEAPON -> copy(weapon = item)
        RpgContent.ARMOR -> copy(armor = item)
        else -> copy(charm = item)
    }

    fun gear(): List<Item> = listOfNotNull(weapon, armor, charm)
}

data class EffectiveStats(
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val thorns: Int,
    val critDenominator: Int,
    val critDamagePercent: Int
)

/**
 * What a game has put at [RpgMap.sites]`[id]`. A home village has no monster ([tier] 0).
 * [clearedBy] is whoever beat the monster; from then on anyone can rest there.
 */
@Serializable
data class Place(
    val id: Int,
    val tier: Int,
    val monsterId: String?,
    val clearedBy: String?,
    /** Damage the castle's guardian still carries from failed attacks. Other monsters heal at once. */
    val wounds: Int = 0,
    val isCastle: Boolean = false,
    /** What the castle's guardian has over the same monster in a lair. */
    val extraHp: Int = 0,
    val extraAttack: Int = 0
) {
    /** The monster this place started with, with the stats it fights with here. */
    fun monster(): MonsterDef? = monsterId?.let { RpgContent.monstersById.getValue(it) }
        ?.let { it.copy(maxHp = it.maxHp + extraHp, attack = it.attack + extraAttack) }

    /** The monster still standing here, if any. */
    fun guard(): MonsterDef? = if (clearedBy == null) monster() else null

    /** That monster ready to fight, with any [wounds]. */
    fun guardCombatant(): Combatant? = guard()?.let { Combatant.ofMonster(it, it.maxHp - wounds) }
}

@Serializable
data class BattleTurn(
    val kind: String,
    val actor: String,
    val damage: Int,
    val critical: Boolean,
    val thorns: Int,
    val actorHp: Int,
    val targetHp: Int
)

@Serializable
data class Encounter(
    val pickIndex: Int,
    val uid: String,
    val placeId: Int = -1,
    val monsterId: String,
    val heroStartHp: Int,
    val heroMaxHp: Int,
    val won: Boolean,
    val turns: List<BattleTurn>,
    val xpGained: Int,
    val dropItem: Item?,
    val dropHerb: Boolean,
    val autoEquipped: Boolean,
    val levelUps: Int,
    val herbUsedAfter: Boolean,
    /** The wounds the monster started the fight with. */
    val monsterWounds: Int = 0
)

@Serializable
data class FinalBattle(
    val first: String,
    val startHp: Map<String, Int>,
    val turns: List<BattleTurn>,
    val winner: String,
    val winReason: String,
    /** Whoever took the castle, fighting with its defence bonus. Null if nobody did in time. */
    val castleHolder: String? = null
)

/** Games saved before the world map have no [places], [roads] or [positions]. */
@Serializable
data class RpgState(
    val phase: String,
    val pickIndex: Int,
    val draftOrder: List<String>,
    val places: List<Place> = emptyList(),
    val roads: List<Road> = emptyList(),
    /** The place each hero is standing on. */
    val positions: Map<String, Int> = emptyMap(),
    val heroes: Map<String, Hero>,
    val lastEncounter: Encounter?,
    val finalBattle: FinalBattle?,
    val winner: String?,
    val winReason: String?,
    /** Every hunt fight so far, oldest first, so the fight at any cleared place can be replayed. */
    val encounters: List<Encounter> = emptyList(),
    /** Which of [RpgMaps] the game is played on. */
    val mapId: String = ""
) {
    /** The map, or null for a game from before there were several. */
    val map: RpgMap? get() = RpgMaps.byId[mapId]

    val castle: Place get() = places.first { it.isCastle }

    fun activePlayer(): String? = draftOrder.getOrNull(pickIndex)

    /** The last fight fought at [placeId], if there has been one. */
    fun encounterAt(placeId: Int): Encounter? = encounters.lastOrNull { it.placeId == placeId }

    /** The places [uid] can move to: one road away from where they stand. */
    fun movesFor(uid: String): List<Int> = positions[uid]?.let { roads.neighbours(it) }.orEmpty()

    /** How many turns [uid] has left, counting the current one. */
    fun turnsLeft(uid: String): Int = draftOrder.drop(pickIndex).count { it == uid }
}

/** Walk to [placeId], one road away, and fight or rest there. */
@Serializable
data class HuntTurn(
    val placeId: Int,
    val boonChoices: List<String> = emptyList(),
    val lootDecision: String? = null
)

object RpgJson {
    val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
}
