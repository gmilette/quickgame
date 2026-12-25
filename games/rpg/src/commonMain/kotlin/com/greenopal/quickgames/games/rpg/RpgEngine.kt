package com.greenopal.quickgames.games.rpg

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
 * Each turn the active hero walks one road. If a monster stands at the other end they fight it:
 * win and they move in, lose and they are driven back to where they came from with half their HP,
 * and the monster stays. A village or cleared place is safe, and resting there restores all HP.
 * Monsters recover between fights, except the castle's guardian: its wounds last.
 *
 * The hero who beats the castle's guardian takes the castle, which heals them and starts the final
 * battle at once, with a defence bonus. If nobody has by the last turn, it starts without one.
 */
object RpgEngine : GameEngine {

    override fun activePlayer(stateJson: String, configJson: String): String {
        val state = decode(stateJson)
        return state.activePlayer() ?: state.draftOrder.last()
    }

    override fun validate(
        stateJson: String,
        submissionJson: String,
        playerId: String,
        configJson: String
    ): EngineValidation {
        val state = decode(stateJson)
        val turn = decodeTurn(submissionJson)
            ?: return EngineValidation.Invalid(listOf("malformedSubmission"))
        if (state.places.size != state.map?.sites?.size) return EngineValidation.Invalid(listOf("olderMap"))
        val errors = buildList {
            if (state.phase != "hunt") {
                add("gameComplete")
            } else if (state.activePlayer() != playerId) {
                add("notActivePlayer")
            }
            when {
                turn.placeId !in state.places.indices -> add("placeOutOfRange")
                turn.placeId !in state.movesFor(playerId) -> add("noRoadThere")
            }
            val hero = state.heroes[playerId]
            if (hero != null) {
                val offers = hero.pendingOffers
                when {
                    offers.isNotEmpty() && turn.boonChoices.isEmpty() -> add("boonChoicesRequired")
                    offers.isEmpty() && turn.boonChoices.isNotEmpty() -> add("boonChoicesNotOwed")
                    offers.size != turn.boonChoices.size -> add("boonChoiceCountMismatch")
                    offers.indices.any { turn.boonChoices[it] !in offers[it] } -> add("boonNotOffered")
                }
                when {
                    hero.pendingLoot != null && turn.lootDecision == null -> add("lootDecisionRequired")
                    hero.pendingLoot == null && turn.lootDecision != null -> add("noLootPending")
                    turn.lootDecision != null && turn.lootDecision !in listOf("EQUIP", "CONVERT") ->
                        add("invalidLootDecision")
                }
            }
        }
        return if (errors.isEmpty()) EngineValidation.Valid else EngineValidation.Invalid(errors)
    }

    override fun apply(
        stateJson: String,
        submissionJson: String,
        playerId: String,
        seed: Long,
        configJson: String
    ): EngineResult {
        val state = decode(stateJson)
        val turn = RpgJson.json.decodeFromString<HuntTurn>(submissionJson)
        val rng = SeededRng(seed)

        var hero = state.heroes.getValue(playerId)
        hero = Progression.applyBoons(hero, turn.boonChoices)
        hero = Progression.resolveLoot(hero, turn.lootDecision, rng)

        val place = state.places[turn.placeId]
        val monster = place.guard()
        var next = if (monster == null) {
            state.copy(
                heroes = state.heroes + (playerId to hero.copy(hp = hero.maxHp)),
                positions = state.positions + (playerId to place.id)
            )
        } else {
            fight(state, playerId, hero, place, monster, rng)
        }
        next = next.copy(pickIndex = state.pickIndex + 1)

        val castleHolder = next.castle.clearedBy
        if (castleHolder != null || next.pickIndex >= next.draftOrder.size) {
            next = runFinalBattle(next, castleHolder, rng)
        }
        return EngineResult(
            stateJson = RpgJson.json.encodeToString(next),
            logJson = null,
            status = if (next.winner != null) GameStatus.COMPLETE else GameStatus.ACTIVE,
            winnerUid = next.winner
        )
    }

    /** The hero attacks the [monster] at [place] from the place they are standing on. */
    private fun fight(
        state: RpgState,
        playerId: String,
        attacker: Hero,
        place: Place,
        monster: MonsterDef,
        rng: SeededRng
    ): RpgState {
        var hero = attacker
        val startHp = hero.hp
        val battleRng = SeededRng(rng.nextUInt().toLong())
        val heroCombatant = Combatant.ofHero(playerId, hero)
        val foe = checkNotNull(place.guardCombatant())
        val outcome = Combat.fight(heroCombatant, foe, battleRng, finalBattle = false)
        val won = outcome.winner == playerId

        var dropItem: Item? = null
        var dropHerb = false
        var autoEquipped = false
        var xpGained = 0
        val levelBefore = hero.level
        var herbUsedAfter = false
        if (won) {
            hero = hero.copy(hp = heroCombatant.hp)
            val slot = RpgContent.slots[rng.nextInt(RpgContent.slots.size)]
            val archetypes = RpgContent.archetypesBySlot.getValue(slot)
            val item = Item(archetypes[rng.nextInt(archetypes.size)], monster.tier)
            dropItem = item
            val herbRoll = rng.nextInt(100) < RpgContent.herbChancePercentByTier[monster.tier - 1]
            if (herbRoll && hero.herbs < RpgContent.MAX_HERBS) {
                dropHerb = true
                hero = hero.copy(herbs = hero.herbs + 1)
            }
            if (hero.itemIn(slot) == null) {
                autoEquipped = true
                hero = hero.withItem(slot, item)
            } else {
                hero = hero.copy(pendingLoot = item)
            }
            xpGained = monster.xp
            hero = Progression.grantXp(hero, monster.xp, rng)
            if (hero.hp < Stats.herbThreshold(hero.maxHp) && hero.herbs > 0) {
                herbUsedAfter = true
                hero = hero.copy(
                    herbs = hero.herbs - 1,
                    hp = (hero.hp + RpgContent.HERB_HEAL).coerceAtMost(hero.maxHp)
                )
            }
        } else {
            hero = hero.copy(hp = (hero.maxHp + 1) / 2)
        }

        val encounter = Encounter(
            pickIndex = state.pickIndex,
            uid = playerId,
            placeId = place.id,
            monsterId = monster.id,
            heroStartHp = startHp,
            heroMaxHp = heroCombatant.maxHp,
            won = won,
            turns = outcome.turns,
            xpGained = xpGained,
            dropItem = dropItem,
            dropHerb = dropHerb,
            autoEquipped = autoEquipped,
            levelUps = hero.level - levelBefore,
            herbUsedAfter = herbUsedAfter,
            monsterWounds = place.wounds
        )

        val placeAfter = when {
            won -> place.copy(clearedBy = playerId)
            place.isCastle -> place.copy(wounds = monster.woundsAfter(foe.hp))
            else -> place
        }
        return state.copy(
            places = state.places.map { if (it.id == place.id) placeAfter else it },
            positions = if (won) state.positions + (playerId to place.id) else state.positions,
            heroes = state.heroes + (playerId to hero),
            lastEncounter = encounter,
            encounters = state.encounters + encounter
        )
    }

    private fun runFinalBattle(state: RpgState, castleHolder: String?, rng: SeededRng): RpgState {
        val firstUid = state.draftOrder[0]
        val secondUid = state.draftOrder[1]
        fun ready(uid: String): Hero {
            val hero = Progression.autoResolve(state.heroes.getValue(uid), rng)
            return if (uid == castleHolder) hero.copy(hp = hero.maxHp) else hero
        }
        val firstHero = ready(firstUid)
        val secondHero = ready(secondUid)
        val a = Combatant.ofHero(firstUid, firstHero, holdsCastle = firstUid == castleHolder)
        val b = Combatant.ofHero(secondUid, secondHero, holdsCastle = secondUid == castleHolder)
        val outcome = Combat.fight(a, b, SeededRng(rng.nextUInt().toLong()), finalBattle = true)
        return state.copy(
            phase = "complete",
            heroes = mapOf(
                firstUid to firstHero.copy(hp = a.hp.coerceAtLeast(0), herbs = a.herbs),
                secondUid to secondHero.copy(hp = b.hp.coerceAtLeast(0), herbs = b.herbs)
            ),
            finalBattle = FinalBattle(
                first = outcome.first,
                startHp = mapOf(firstUid to firstHero.hp, secondUid to secondHero.hp),
                turns = outcome.turns,
                winner = outcome.winner,
                winReason = outcome.reason,
                castleHolder = castleHolder
            ),
            winner = outcome.winner,
            winReason = outcome.reason
        )
    }

    private fun decode(stateJson: String): RpgState = RpgJson.json.decodeFromString(stateJson)

    private fun decodeTurn(submissionJson: String): HuntTurn? =
        runCatching { RpgJson.json.decodeFromString<HuntTurn>(submissionJson) }.getOrNull()
}

object RpgDefinition : GameDefinition {
    override val gameType = GameType.MINI_RPG
    override val displayName = "Mini RPG"
    override val configVariants = MapSize.entries.map { it.id }
    override val defaultVariant = MapSize.LARGE.id
    override val variantTitle = "Map size"
    override val engineVersion = 2
    override val turnDeadlineHours = RpgContent.TURN_DEADLINE_HOURS

    override fun configJson(variant: String): String = """{"variant":"$variant"}"""

    override fun variantLabel(variant: String): String {
        val size = MapSize.byId(variant) ?: return variant
        return "${size.label} (${size.monsters} monsters, ${size.turns / 2} turns each)"
    }

    override fun variantName(variant: String): String = MapSize.byId(variant)?.label ?: variant

    override fun engine(): GameEngine = RpgEngine

    override fun bot(): GameBot = RpgPracticeBot

    override fun initialStateJson(configJson: String, players: List<PlayerRef>, seed: Long): String {
        val ordered = players.sortedBy { it.playerIndex }.map { it.uid }
        val size = MapSize.entries.firstOrNull { "\"${it.id}\"" in configJson } ?: MapSize.LARGE
        val draftOrder = List(size.turns) { pick ->
            ordered[RpgContent.draftPattern[pick % RpgContent.draftPattern.size]]
        }
        val rng = SeededRng(seed)
        val maps = RpgMaps.ofSize(size)
        val map = maps[rng.nextInt(maps.size)]
        val state = RpgState(
            phase = "hunt",
            pickIndex = 0,
            draftOrder = draftOrder,
            places = map.generatePlaces(rng),
            roads = map.generateRoads(rng),
            positions = ordered.zip(map.homes).toMap(),
            heroes = ordered.associateWith { Progression.newHero() },
            lastEncounter = null,
            finalBattle = null,
            winner = null,
            winReason = null,
            mapId = map.id
        )
        return RpgJson.json.encodeToString(state)
    }
}
