package com.greenopal.quickgames.games.homestead

import kotlin.math.abs

/**
 * A greedy computer opponent for practice games. Every submission is one action, so the bot is
 * asked once per action and looks at the state afresh each time:
 *
 * - Setup: the empty corner with the best dice odds, favouring resources it doesn't produce yet,
 *   and a road toward the best corner beyond it.
 * - Main phase: build the best city, then settlement, then (when no corner is in reach) a road
 *   toward a good corner. Otherwise it picks the cheapest goal to save for, trades 3:1 from its
 *   surplus toward it, buys a card when that doesn't set the goal back, and ends its turn.
 *
 * Homestead has no hidden information apart from the deck order, which is never stored, so the
 * bot reads the same state every player sees.
 */
object HomesteadBot {

    fun turn(state: HomesteadState, uid: String): Action {
        if (state.phase == Phase.SETUP) return setup(state, uid)
        val pending = state.pending
        if (pending != null) return resolvePending(state, pending, uid)
        return mainAction(state, uid)
    }

    // ---- Setup ----

    private fun setup(state: HomesteadState, uid: String): Action {
        val production = production(state, uid)
        val vertex = Rules.setupVertices(state)
            .filter { Rules.setupEdges(state, it).isNotEmpty() }
            .maxBy { vertexValue(state, it, production) }
        val placed = state.copy(buildings = state.buildings + (vertex to Building(uid, city = false)))
        val after = production(placed, uid)
        val edge = Rules.setupEdges(state, vertex).maxBy { roadValue(placed, uid, it, after) }
        return Action(ActionType.SETUP, vertex = vertex, edge = edge)
    }

    // ---- Card choices ----

    private fun resolvePending(state: HomesteadState, pending: Pending, uid: String): Action {
        val me = state.players.getValue(uid)
        return when (pending.kind) {
            PendingKind.FREE_ROADS -> Action(ActionType.ROAD, edge = bestRoad(state, uid))
            PendingKind.WINDFALL -> {
                var hand = me
                val picks = mutableListOf<String>()
                repeat(pending.count) {
                    val pick = wanted(state, uid, hand)
                    picks += pick
                    hand = hand.plus(pick, 1)
                }
                Action(ActionType.CHOOSE, resources = picks)
            }
            else -> {
                val rival = state.players.getValue(state.opponentOf(uid))
                val shortfall = goal(state, uid, me)?.let { shortfalls(me, it) } ?: emptyMap()
                val pick = Res.all.maxWith(
                    compareBy<String> { rival.count(it) }.thenBy { shortfall[it] ?: 0 }
                )
                Action(ActionType.CHOOSE, resources = listOf(pick))
            }
        }
    }

    // ---- Main phase ----

    private fun mainAction(state: HomesteadState, uid: String): Action {
        val me = state.players.getValue(uid)
        val production = production(state, uid)
        val cityVertices = Rules.legalCityVertices(state, uid)
        val settlementVertices = Rules.legalSettlementVertices(state, uid)
        val roadEdges = Rules.legalRoadEdges(state, uid)
        val deckLeft = state.deck.values.sum() > 0
        val needRoad = needRoad(state, uid, settlementVertices, roadEdges)

        if (cityVertices.isNotEmpty() && me.canAfford(Costs.city)) {
            return Action(ActionType.CITY, vertex = cityVertices.maxBy { pipsAt(state, it) })
        }
        if (settlementVertices.isNotEmpty() && me.canAfford(Costs.settlement)) {
            return Action(ActionType.SETTLEMENT, vertex = settlementVertices.maxBy { vertexValue(state, it, production) })
        }
        if (needRoad && me.canAfford(Costs.road)) {
            return Action(ActionType.ROAD, edge = bestRoad(state, uid))
        }

        val goal = goal(state, uid, me)
        if (deckLeft && me.canAfford(Costs.card)) {
            val harmless = goal == null || goal == Costs.card ||
                deficit(me.minus(Costs.card), goal) == deficit(me, goal)
            if (harmless || me.total() > Limits.HAND_LIMIT) return Action(ActionType.BUY_CARD)
        }

        if (goal != null && deficit(me, goal) > 0) {
            val give = Res.all
                .filter { me.count(it) - (goal[it] ?: 0) >= Limits.TRADE_RATE }
                .maxByOrNull { me.count(it) - (goal[it] ?: 0) }
            if (give != null) {
                val shortfall = shortfalls(me, goal)
                val get = Res.all
                    .filter { (shortfall[it] ?: 0) > 0 }
                    .maxWith(compareBy<String> { shortfall[it] ?: 0 }.thenBy { -(production[it] ?: 0) })
                return Action(ActionType.TRADE, give = give, get = get)
            }
        }

        // Too many cards risks losing half on a 7: spend on a road if nothing better is possible.
        if (me.total() > Limits.HAND_LIMIT && roadEdges.isNotEmpty() && me.canAfford(Costs.road)) {
            return Action(ActionType.ROAD, edge = bestRoad(state, uid))
        }
        return Action(ActionType.END_TURN)
    }

    /** A road is worth building only when no corner is in reach for a new settlement. */
    private fun needRoad(state: HomesteadState, uid: String, settlementVertices: List<Int>, roadEdges: List<Int>): Boolean =
        settlementVertices.isEmpty() &&
            Rules.settlementCount(state, uid) < Limits.SETTLEMENTS &&
            roadEdges.isNotEmpty()

    /**
     * What to save for: the reachable build with the fewest missing cards. Cards count as two
     * more missing, so the bot prefers buildings, which are sure points.
     */
    private fun goal(state: HomesteadState, uid: String, hand: PlayerState): Map<String, Int>? {
        val settlementVertices = Rules.legalSettlementVertices(state, uid)
        val roadEdges = Rules.legalRoadEdges(state, uid)
        val options = buildList {
            if (Rules.legalCityVertices(state, uid).isNotEmpty()) add(Costs.city to 0)
            if (settlementVertices.isNotEmpty()) add(Costs.settlement to 0)
            if (needRoad(state, uid, settlementVertices, roadEdges)) add(Costs.road to 0)
            if (state.deck.values.sum() > 0) add(Costs.card to 2)
        }
        return options.minByOrNull { (cost, penalty) -> deficit(hand, cost) + penalty }?.first
    }

    /** The resource most worth getting: the goal's biggest shortfall, else the one produced least. */
    private fun wanted(state: HomesteadState, uid: String, hand: PlayerState): String {
        val production = production(state, uid)
        val shortfall = goal(state, uid, hand)?.let { shortfalls(hand, it) } ?: emptyMap()
        return Res.all.maxWith(
            compareBy<String> { shortfall[it] ?: 0 }.thenBy { -(production[it] ?: 0) }.thenBy { -hand.count(it) }
        )
    }

    private fun shortfalls(hand: PlayerState, cost: Map<String, Int>): Map<String, Int> =
        cost.mapValues { (resource, n) -> maxOf(0, n - hand.count(resource)) }

    private fun deficit(hand: PlayerState, cost: Map<String, Int>): Int = shortfalls(hand, cost).values.sum()

    // ---- Board evaluation ----

    /** Ways to roll a hex's number with two dice. */
    private fun pips(number: Int): Int = 6 - abs(7 - number)

    private fun pipsAt(state: HomesteadState, vertex: Int): Int =
        HexBoard.vertexHexes[vertex].sumOf { pips(state.hexes[it].number) }

    /** Dice odds per resource from [uid]'s buildings, cities counting double. */
    private fun production(state: HomesteadState, uid: String): Map<String, Int> {
        val out = Res.all.associateWith { 0 }.toMutableMap()
        for ((vertex, building) in state.buildings) {
            if (building.owner != uid) continue
            for (hex in HexBoard.vertexHexes[vertex]) {
                val tile = state.hexes[hex]
                out[tile.resource] = out.getValue(tile.resource) + pips(tile.number) * (if (building.city) 2 else 1)
            }
        }
        return out
    }

    /** How good a corner is to settle: its dice odds, with a bonus for resources not yet produced. */
    private fun vertexValue(state: HomesteadState, vertex: Int, production: Map<String, Int>): Int {
        val hexes = HexBoard.vertexHexes[vertex].map { state.hexes[it] }
        val odds = hexes.sumOf { 2 * pips(it.number) }
        val fresh = hexes.map { it.resource }.distinct().count { (production[it] ?: 0) == 0 }
        return odds + 3 * fresh
    }

    private fun bestRoad(state: HomesteadState, uid: String): Int {
        val production = production(state, uid)
        return Rules.legalRoadEdges(state, uid).maxBy { roadValue(state, uid, it, production) }
    }

    /**
     * A road is worth the best empty corner it newly opens up, plus the best corner one step
     * further on, plus a little for lengthening the longest road.
     */
    private fun roadValue(state: HomesteadState, uid: String, edge: Int, production: Map<String, Int>): Int {
        val after = state.copy(roads = state.roads + (edge to uid))
        val ends = HexBoard.edges[edge]
        var best = 0
        for (vertex in listOf(ends.a, ends.b)) {
            if (vertex in state.buildings) continue
            val newlyReached = HexBoard.vertexEdges[vertex].none { it != edge && state.roads[it] == uid }
            val here = if (newlyReached) 2 * vertexValue(state, vertex, production) else 0
            val beyond = HexBoard.vertexEdges[vertex]
                .filter { it !in after.roads }
                .map { HexBoard.otherEnd(it, vertex) }
                .filter { it !in state.buildings }
                .maxOfOrNull { vertexValue(state, it, production) } ?: 0
            best = maxOf(best, here + beyond)
        }
        val longer = Rules.longestRoad(after, uid) - Rules.longestRoad(state, uid)
        return best + 4 * longer
    }
}
