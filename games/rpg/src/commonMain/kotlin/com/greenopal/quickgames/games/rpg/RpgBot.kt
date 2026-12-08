package com.greenopal.quickgames.games.rpg

import com.greenopal.quickgames.core.engine.GameBot
import com.greenopal.quickgames.core.engine.SeededRng

/**
 * A computer opponent for practice games. It reads only the public state (Mini RPG has no hidden
 * information) and plays greedily, judging every choice by simulating fights with the game's own
 * combat rules:
 *
 * - Boons and loot: keep whichever option makes the hero strongest, measured against the tier 2-4
 *   monsters and, weighted most, the rival hero it will meet in the final battle.
 * - Hunting: take the open square with the best expected reward (XP plus the tier of the dropped
 *   item, scaled by the chance of winning and by how much HP the hero would have left).
 *
 * The simulations use their own fixed seeds, never the game's, so the bot can't see the future.
 */
class RpgBot {

    fun turn(state: RpgState, uid: String): HuntTurn {
        var hero = state.heroes.getValue(uid)
        val rival = state.heroes.entries.firstOrNull { it.key != uid }?.value
        val seed = state.pickIndex * 7919L + 17L

        val boonChoices = hero.pendingOffers.map { offer ->
            val best = offer.maxBy { boon -> power(Progression.applyBoons(hero, listOf(boon)), uid, rival, seed) }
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
            if (power(equipped, uid, rival, seed) > power(kept, uid, rival, seed) + EQUIP_MARGIN) "EQUIP" else "CONVERT"
        }
        if (lootDecision != null) {
            // Only the gear matters for the hunt below; XP from converting is granted after it.
            hero = Progression.resolveLoot(hero, lootDecision, SeededRng(seed))
        }

        val lastPick = state.draftOrder.drop(state.pickIndex + 1).none { it == uid }
        val square = state.squares
            .filter { it.claimedBy == null }
            .maxBy { huntValue(hero, uid, it, lastPick, seed) }
        return HuntTurn(square.id, boonChoices, lootDecision)
    }

    /** How strong [hero] is at full HP: a weighted score of simulated fights, higher is better. */
    private fun power(hero: Hero, uid: String, rival: Hero?, seed: Long): Double {
        val rested = hero.copy(hp = hero.maxHp)
        var total = 0.0
        var weight = 0.0
        for (monster in REFERENCE_MONSTERS) {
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

    /** The expected reward for hunting [square] now. */
    private fun huntValue(hero: Hero, uid: String, square: Square, lastPick: Boolean, seed: Long): Double {
        val monster = RpgContent.monstersById.getValue(square.monsterId)
        val levelsUp = hero.level < RpgContent.MAX_LEVEL &&
            hero.xp + monster.xp >= RpgContent.xpThresholds[hero.level - 1]
        var wins = 0
        var hpLeft = 0.0
        repeat(HUNT_SIMS) { sim ->
            val me = Combatant.ofHero(uid, hero)
            val outcome = Combat.fight(me, Combatant.ofMonster(monster), SeededRng(seed * 131 + sim), false)
            if (outcome.winner == uid) {
                wins += 1
                // A level-up heals fully before the next fight (or the final battle).
                hpLeft += if (levelsUp) 1.0 else me.hp.coerceAtLeast(0).toDouble() / me.maxHp
            }
        }
        if (wins == 0) return 0.0
        val winChance = wins.toDouble() / HUNT_SIMS
        val healthAfter = hpLeft / wins
        // On the last pick the hero goes straight into the final battle with whatever HP is left.
        val healthWeight = if (lastPick) 0.8 else 0.4
        val reward = monster.xp + ITEM_VALUE_PER_TIER * monster.tier
        return winChance * reward * (1.0 - healthWeight + healthWeight * healthAfter)
    }

    private companion object {
        const val POWER_SIMS = 12
        const val HUNT_SIMS = 24
        const val RIVAL_WEIGHT = 3.0
        const val EQUIP_MARGIN = 0.005
        const val ITEM_VALUE_PER_TIER = 4
        const val RIVAL_ID = "rival"
        val REFERENCE_MONSTERS = RpgContent.monsters.filter { it.tier >= 2 }
    }
}

internal object RpgPracticeBot : GameBot {
    private val bot = RpgBot()

    override fun turnJson(viewJson: String, uid: String, configJson: String): String =
        RpgJson.json.encodeToString(bot.turn(RpgJson.json.decodeFromString<RpgState>(viewJson), uid))
}
