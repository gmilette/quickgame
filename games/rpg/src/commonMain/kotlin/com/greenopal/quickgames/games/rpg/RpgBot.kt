package com.greenopal.quickgames.games.rpg

import com.greenopal.quickgames.core.engine.GameBot
import com.greenopal.quickgames.core.engine.SeededRng
import kotlin.math.pow

/**
 * A computer opponent for practice games. It reads only the public state (Mini RPG has no hidden
 * information) and judges every choice by simulating fights with the game's own combat rules:
 *
 * - Boons and loot: keep whichever option makes the hero strongest, measured against the game's
 *   tier 2-4 monsters and, weighted most, the rival hero it will meet in the final battle.
 * - Moving: look a few roads ahead for the route with the best expected reward (XP plus the tier
 *   of the dropped item), counting HP lost on the way and rests to get it back.
 * - The castle: worth heading for once the hero is likely to beat both its guardian and then the
 *   rival, and worth a gamble when turns are running out or the rival is about to take it.
 *
 * The simulations use their own fixed seeds, never the game's, so the bot can't see the future.
 */
class RpgBot {

    fun turn(state: RpgState, uid: String): HuntTurn {
        var hero = state.heroes.getValue(uid)
        val rival = state.heroes.entries.firstOrNull { it.key != uid }?.value
        val seed = state.pickIndex * 7919L + 17L
        val foes = state.places.filter { it.tier >= 2 && !it.isCastle }.mapNotNull { it.monster() }.distinctBy { it.id }

        val boonChoices = hero.pendingOffers.map { offer ->
            val best = offer.maxBy { boon -> power(Progression.applyBoons(hero, listOf(boon)), uid, rival, foes, seed) }
            hero = Progression.applyBoons(hero, listOf(best))
            best
        }

        val loot = hero.pendingLoot
        val lootDecision = if (loot == null) {
            null
        } else {
            val slot = RpgContent.itemsById.getValue(loot.archetype).slot
            val equipped = hero.withItem(slot, loot).copy(pendingLoot = null)
            val kept = hero.copy(pendingLoot = null)
            if (power(equipped, uid, rival, foes, seed) > power(kept, uid, rival, foes, seed) + EQUIP_MARGIN) "EQUIP" else "CONVERT"
        }
        if (lootDecision != null) {
            // Only the gear matters for the hunt below; XP from converting is granted after it.
            hero = Progression.resolveLoot(hero, lootDecision, SeededRng(seed))
        }

        return HuntTurn(Route(state, uid, hero, seed).best(), boonChoices, lootDecision)
    }

    /** The odds of a fight: the chance of winning, and the share of HP left after a win. */
    private class Odds(val win: Double, val hpLeft: Double)

    /** Plans one move for [hero] by searching the next few steps along the roads. */
    private inner class Route(val state: RpgState, val uid: String, val hero: Hero, val seed: Long) {
        private val oddsCache = HashMap<Triple<Boolean, Int, Int>, Odds>()
        private val turnsLeft = state.turnsLeft(uid)
        private val start = state.positions.getValue(uid)
        private val toCastle = state.roads.distancesFrom(state.castle.id)

        /** The chance of beating the rival in the final battle, right after taking the castle. */
        private val finalOdds: Double = run {
            val rivalId = state.heroes.keys.first { it != uid }
            val rival = state.heroes.getValue(rivalId)
            var wins = 0
            repeat(HUNT_SIMS) { sim ->
                val me = Combatant.ofHero(uid, hero.copy(hp = hero.maxHp), holdsCastle = true)
                val other = Combatant.ofHero(rivalId, rival)
                if (Combat.fight(me, other, SeededRng(seed * 17 + sim), finalBattle = true).winner == uid) wins += 1
            }
            wins.toDouble() / HUNT_SIMS
        }

        /** How sure the bot wants to be of taking the castle and then winning before it tries. */
        private val nerve: Double = run {
            val rivalId = state.heroes.keys.first { it != uid }
            val rival = state.heroes.getValue(rivalId)
            val rivalClose = toCastle.getValue(state.positions.getValue(rivalId)) == 1
            val rivalReady = rivalClose && odds(rival, state.castle, rival.hp).win >= 0.5
            if (rivalReady || turnsLeft <= toCastle.getValue(start) + 1) LOW_NERVE else HIGH_NERVE
        }

        fun best(): Int = state.movesFor(uid).maxBy { step(it, hero.hp, hero.xp, emptySet(), SEARCH_DEPTH) }

        /** What moving to [to] is worth, with [hp] and [xp] so far and [cleared] beaten on the way. */
        private fun step(to: Int, hp: Int, xp: Int, cleared: Set<Int>, depth: Int): Double {
            val guard = state.places[to].guard()?.takeIf { to !in cleared }
                ?: return NEXT_STEP * onward(to, hero.maxHp, xp, cleared, depth)
            val odds = odds(hero, state.places[to], hp)
            if (state.places[to].isCastle) {
                val stepsBefore = SEARCH_DEPTH - depth
                val chance = finalOdds * if (turnsLeft - stepsBefore >= 2) siegeOdds(hp) else odds.win
                return if (chance >= nerve) CASTLE_VALUE * chance else 0.0
            }
            val newXp = xp + guard.xp
            // A level-up heals fully before the next fight.
            val levelsUp = RpgContent.xpThresholds.any { it in (xp + 1)..newXp }
            val hpAfter = if (levelsUp) hero.maxHp else (odds.hpLeft * hero.maxHp).toInt().coerceAtLeast(1)
            val reward = guard.xp + ITEM_VALUE_PER_TIER * guard.tier
            return odds.win * (reward + NEXT_STEP * onward(to, hpAfter, newXp, cleared + to, depth))
        }

        private fun onward(from: Int, hp: Int, xp: Int, cleared: Set<Int>, depth: Int): Double {
            val stepsTaken = SEARCH_DEPTH - depth + 1
            if (depth == 1 || stepsTaken >= turnsLeft) {
                // Out of turns the hero goes into the final battle with whatever HP is left.
                return if (stepsTaken >= turnsLeft) LAST_HP_VALUE * hp / hero.maxHp else castlePull(from, turnsLeft - stepsTaken)
            }
            return state.roads.neighbours(from).maxOf { step(it, hp, xp, cleared, depth - 1) }
        }

        /** Draws a hero who is ready for the castle towards it from beyond the end of the search. */
        private fun castlePull(from: Int, turnsAfter: Int): Double {
            val away = toCastle.getValue(from)
            if (away > turnsAfter) return 0.0
            val chance = siegeOdds(hero.maxHp) * finalOdds
            return if (chance >= nerve) CASTLE_VALUE * chance * NEXT_STEP.pow(away) else 0.0
        }

        private val siegeCache = HashMap<Int, Double>()

        /**
         * The chance of taking the castle in two assaults, the second at half HP against a guardian
         * wounded by the first. The second counts for less, as the rival may get in between.
         */
        private fun siegeOdds(hp: Int): Double = siegeCache.getOrPut(hp) {
            val castle = state.castle
            val guardian = checkNotNull(castle.guard())
            var total = 0.0
            repeat(HUNT_SIMS) { sim ->
                val rng = SeededRng(seed * 173 + sim)
                val foe = checkNotNull(castle.guardCombatant())
                if (Combat.fight(Combatant.ofHero(uid, hero.copy(hp = hp)), foe, rng, false).winner == uid) {
                    total += 1.0
                } else {
                    val wounded = Combatant.ofMonster(guardian, guardian.maxHp - guardian.woundsAfter(foe.hp))
                    val again = Combatant.ofHero(uid, hero.copy(hp = (hero.maxHp + 1) / 2))
                    if (Combat.fight(again, wounded, rng, false).winner == uid) total += SECOND_ASSAULT
                }
            }
            total / HUNT_SIMS
        }

        /** Rounded to eighths of max HP, so the search only simulates each fight a few times. */
        private fun odds(fighter: Hero, place: Place, hp: Int): Odds {
            val eighths = (hp * 8 + fighter.maxHp / 2) / fighter.maxHp
            return oddsCache.getOrPut(Triple(fighter === hero, place.id, eighths)) {
                val rounded = (fighter.maxHp * eighths / 8).coerceAtLeast(1)
                var wins = 0
                var hpLeft = 0.0
                repeat(HUNT_SIMS) { sim ->
                    val me = Combatant.ofHero(uid, fighter.copy(hp = rounded))
                    val foe = checkNotNull(place.guardCombatant())
                    val outcome = Combat.fight(me, foe, SeededRng(seed * 131 + sim), false)
                    if (outcome.winner == uid) {
                        wins += 1
                        hpLeft += me.hp.coerceAtLeast(0).toDouble() / me.maxHp
                    }
                }
                Odds(wins.toDouble() / HUNT_SIMS, if (wins == 0) 0.0 else hpLeft / wins)
            }
        }
    }

    /** How strong [hero] is at full HP: a weighted score of simulated fights, higher is better. */
    private fun power(hero: Hero, uid: String, rival: Hero?, foes: List<MonsterDef>, seed: Long): Double {
        val rested = hero.copy(hp = hero.maxHp)
        var total = 0.0
        var weight = 0.0
        for (monster in foes) {
            total += fightScore(rested, uid, seed) { Combatant.ofMonster(monster) }
            weight += 1.0
        }
        if (rival != null) {
            val rivalRested = rival.copy(hp = rival.maxHp)
            total += RIVAL_WEIGHT * fightScore(rested, uid, seed, finalBattle = true) {
                Combatant.ofHero(RIVAL_ID, rivalRested)
            }
            weight += RIVAL_WEIGHT
        }
        return total / weight
    }

    /**
     * Average over [POWER_SIMS] fights: 1 plus a bonus for HP left on a win, or a share of the
     * damage dealt on a loss, so even hopeless fights still rank the options.
     */
    private fun fightScore(
        hero: Hero,
        uid: String,
        seed: Long,
        finalBattle: Boolean = false,
        foe: () -> Combatant
    ): Double {
        var total = 0.0
        repeat(POWER_SIMS) { sim ->
            val me = Combatant.ofHero(uid, hero)
            val other = foe()
            val outcome = Combat.fight(me, other, SeededRng(seed * 31 + sim), finalBattle)
            total += if (outcome.winner == uid) {
                1.0 + 0.3 * me.hp.coerceAtLeast(0) / me.maxHp
            } else {
                0.5 * (other.maxHp - other.hp.coerceAtLeast(0)) / other.maxHp
            }
        }
        return total / POWER_SIMS
    }

    private companion object {
        const val SEARCH_DEPTH = 5

        /** Rewards further along a route count a little less: the rival may get there first. */
        const val NEXT_STEP = 0.85
        const val CASTLE_VALUE = 200.0
        const val LAST_HP_VALUE = 40.0
        const val HIGH_NERVE = 0.4
        const val LOW_NERVE = 0.2
        const val SECOND_ASSAULT = 0.7
        const val POWER_SIMS = 12
        const val HUNT_SIMS = 24
        const val RIVAL_WEIGHT = 3.0
        const val EQUIP_MARGIN = 0.005
        const val ITEM_VALUE_PER_TIER = 4
        const val RIVAL_ID = "rival"
    }
}

internal object RpgPracticeBot : GameBot {
    private val bot = RpgBot()

    override fun turnJson(viewJson: String, uid: String, configJson: String): String =
        RpgJson.json.encodeToString(bot.turn(RpgJson.json.decodeFromString<RpgState>(viewJson), uid))
}
