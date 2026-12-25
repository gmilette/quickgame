package com.greenopal.quickgames.games.spiceroad

class BotStyle(
    val name: String,
    val wantRoyal: Boolean = true,
    val buildFrom: Double = 0.5,
    val upgrades: Boolean = true
)

object SpiceBot {

    /** Moves the caravans first, then picks the action with whatever they brought home. */
    fun turn(state: SpiceState, uid: String, style: BotStyle): SpiceTurn {
        val moves = caravanMoves(state, uid)
        val moved = SpiceRules.move(state, uid, moves).state ?: state
        return action(moved, uid, style).copy(moves = moves)
    }

    /** Spice value per turn that one caravan running to [tile] brings home, or 0 if it isn't worth it. */
    fun rate(state: SpiceState, uid: String, tile: Tile): Double {
        val turns = SpiceRules.runTurns(state, uid, tile.id) ?: return 0.0
        val turnsLeft = state.totalHours - state.hour + 1
        if (turns > turnsLeft) return 0.0
        return (tile.spice?.price ?: 0).toDouble() * state.traders.getValue(uid).capacity / turns
    }

    /**
     * Keeps loaded caravans and those already running to one of the best tiles on auto-run, and
     * steers the rest by hand towards the best tile nobody is working yet.
     */
    fun caravanMoves(state: SpiceState, uid: String): List<CaravanMove> {
        val trader = state.traders.getValue(uid)
        val best = SpiceRules.ownedSources(state, uid)
            .filter { rate(state, uid, it) > 0.0 }
            .sortedByDescending { rate(state, uid, it) }
            .map { it.id }
            .take(trader.caravans.size)
        val taken = trader.caravans.mapNotNull { it.from }.toMutableSet()
        val moves = mutableListOf<CaravanMove>()
        trader.caravans.forEachIndexed { i, caravan ->
            if (caravan.load > 0) return@forEachIndexed
            val keep = caravan.route?.takeIf { it in best && it !in taken }
            if (keep != null) {
                taken += keep
                return@forEachIndexed
            }
            val target = best.firstOrNull { it !in taken } ?: return@forEachIndexed
            taken += target
            val path = SpiceRules.path(state, uid, state.positionOf(uid, caravan), target) ?: return@forEachIndexed
            moves += CaravanMove(i, path.take(trader.moves))
        }
        return moves
    }

    private fun action(state: SpiceState, uid: String, style: BotStyle): SpiceTurn {
        val trader = state.traders.getValue(uid)
        val owned = SpiceRules.ownedSources(state, uid)
        val hoursLeft = state.totalHours - state.hour + 1
        val buildPhase = state.hour >= 1 + (state.totalHours * style.buildFrom).toInt()

        fun rate(tile: Tile): Double = this.rate(state, uid, tile)

        val target = SpiceRules.claimable(state, uid)
            .filter { rate(it) > 0.0 }
            .filter { SpiceRules.claimCost(it) == 0 || (style.wantRoyal && pay(trader, SpiceRules.claimCost(it), 0) != null) }
            .maxByOrNull { rate(it) }

        fun explore(): SpiceTurn? = target?.let {
            SpiceTurn(SpiceContent.EXPLORE, tile = it.id, payment = pay(trader, SpiceRules.claimCost(it), 0)!!)
        }

        fun monument(): SpiceTurn? =
            pay(trader, SpiceContent.monumentCost(trader.monuments), SpiceContent.monumentKinds(trader.monuments))
                ?.let { SpiceTurn(SpiceContent.MONUMENT, payment = it) }

        fun upgrade(action: String): SpiceTurn? {
            if (!style.upgrades || hoursLeft <= 4) return null
            val cost = SpiceRules.upgradeCost(trader, action) ?: return null
            return pay(trader, cost, 0)?.let { SpiceTurn(action, payment = it) }
        }

        val worked = owned.map { rate(it) }.sortedDescending()
        val worstWorked = worked.getOrNull(trader.caravans.size - 1) ?: 0.0
        val betterRoute = target != null && rate(target) > worstWorked

        val choice = (if (buildPhase) monument() else null)
            ?: (if (betterRoute) explore() else null)
            ?: (if (owned.size > trader.caravans.size) upgrade(SpiceContent.HIRE) else null)
            ?: upgrade(SpiceContent.CAMELS)
            ?: upgrade(SpiceContent.LOADS)
            ?: monument()
            ?: explore()
            ?: SpiceTurn(SpiceContent.WAIT)

        return choice
    }

    fun pay(trader: Trader, cost: Int, kinds: Int): Map<Spice, Int>? = SpiceRules.suggestPayment(trader, cost, kinds)
}
