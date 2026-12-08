package com.greenopal.quickgames.games.spiceroad

class TurnOutcome(val state: SpiceState?, val errors: List<String>)

object SpiceRules {

    fun value(units: Map<Spice, Int>): Int = units.entries.sumOf { it.key.price * it.value }

    fun ownedSources(state: SpiceState, uid: String): List<Tile> =
        state.tiles.filter { it.kind == SpiceContent.SOURCE && it.owner == uid }

    fun claimable(state: SpiceState, uid: String): List<Tile> {
        val reach = mutableSetOf<Int>()
        val bases = state.tiles.filter { it.owner == uid }.map { it.id }
        for (base in bases) {
            for (n in SpiceContent.neighbours(base)) {
                reach += n
                if (n == SpiceContent.OASIS) reach += SpiceContent.neighbours(n)
            }
        }
        return state.tiles.filter {
            it.id in reach && it.kind == SpiceContent.SOURCE && it.faceUp && it.owner == null &&
                (it.reservedFor == null || it.reservedFor == uid)
        }
    }

    fun claimCost(tile: Tile): Int = if (tile.spice?.royal == true) SpiceContent.ROYAL_TRIBUTE else 0

    /** A caravan may enter any square except the opponent's tiles. */
    fun passable(state: SpiceState, uid: String, id: Int): Boolean {
        val owner = state.tiles[id].owner
        return owner == null || owner == uid
    }

    /** The shortest path from [from] to [to], excluding [from], or null if the opponent's tiles cut it off. */
    fun path(state: SpiceState, uid: String, from: Int, to: Int): List<Int>? {
        if (from == to) return emptyList()
        val previous = mutableMapOf(from to from)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val at = queue.removeFirst()
            for (n in SpiceContent.neighbours(at)) {
                if (n in previous || !passable(state, uid, n)) continue
                previous[n] = at
                if (n == to) {
                    val steps = mutableListOf(n)
                    while (previous.getValue(steps.last()) != from) steps += previous.getValue(steps.last())
                    return steps.reversed()
                }
                queue += n
            }
        }
        return null
    }

    fun routeLength(state: SpiceState, uid: String, target: Int): Int? =
        path(state, uid, state.homeOf(uid), target)?.size

    /** Turns a caravan takes, on average, to run from home to [target] and back. */
    fun runTurns(state: SpiceState, uid: String, target: Int): Double? {
        val length = routeLength(state, uid, target) ?: return null
        return 2.0 * length / state.traders.getValue(uid).moves
    }

    /** The squares a caravan standing on [from] can reach this turn. */
    fun reachable(state: SpiceState, uid: String, from: Int): Set<Int> {
        val moves = state.traders.getValue(uid).moves
        val dist = mutableMapOf(from to 0)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val at = queue.removeFirst()
            if (dist.getValue(at) == moves) continue
            for (n in SpiceContent.neighbours(at)) {
                if (n in dist || !passable(state, uid, n)) continue
                dist[n] = dist.getValue(at) + 1
                queue += n
            }
        }
        return dist.keys
    }

    fun upgradeCost(trader: Trader, action: String): Int? = when (action) {
        SpiceContent.HIRE -> SpiceContent.hireCosts.getOrNull(trader.caravans.size - 1)
        SpiceContent.LOADS -> SpiceContent.loadCosts.getOrNull(trader.loadLevel)
        SpiceContent.CAMELS -> SpiceContent.camelCosts.getOrNull(trader.camelLevel)
        else -> null
    }

    fun cost(state: SpiceState, uid: String, action: String, tile: Int?): Int? {
        val trader = state.traders.getValue(uid)
        return when (action) {
            SpiceContent.EXPLORE -> state.tiles.getOrNull(tile ?: -1)?.let { claimCost(it) }
            SpiceContent.MONUMENT -> SpiceContent.monumentCost(trader.monuments)
            SpiceContent.WAIT -> 0
            else -> upgradeCost(trader, action)
        }
    }

    fun suggestPayment(trader: Trader, cost: Int, kinds: Int): Map<Spice, Int>? {
        if (cost == 0) return emptyMap()
        val held = trader.stock.filterValues { it > 0 }
        if (held.size < kinds || trader.stockValue() < cost) return null
        val payment = mutableMapOf<Spice, Int>()
        held.keys.sortedBy { it.price }.take(kinds).forEach { payment[it] = 1 }
        val units = held.flatMap { (spice, n) -> List(n - (payment[spice] ?: 0)) { spice } }.sortedBy { it.price }
        for (spice in units) {
            if (value(payment) >= cost) break
            payment[spice] = (payment[spice] ?: 0) + 1
        }
        for (spice in payment.keys.sortedByDescending { it.price }) {
            while (payment.getValue(spice) > 0 &&
                value(payment) - spice.price >= cost &&
                (payment.getValue(spice) > 1 || payment.count { it.value > 0 } > kinds)
            ) {
                payment[spice] = payment.getValue(spice) - 1
            }
        }
        return payment.filterValues { it > 0 }.takeIf { value(it) >= cost && it.size >= kinds }
    }

    /**
     * Moves [uid]'s caravans: first the ones in [moves], by hand, then every other caravan with a
     * route runs it on its own. A caravan fills up when it ends a hand move on one of its owner's
     * source tiles (or reaches its route tile on its own), and unloads when it steps onto home.
     */
    fun move(state: SpiceState, uid: String, moves: List<CaravanMove>): TurnOutcome {
        val trader = state.traders[uid] ?: return fail("unknownPlayer")
        if (moves.any { it.caravan !in trader.caravans.indices }) return fail("unknownCaravan")
        if (moves.map { it.caravan }.toSet().size != moves.size) return fail("caravanMovedTwice")

        val home = state.homeOf(uid)
        val caravans = trader.caravans.toMutableList()
        var stock = trader.stock
        val deliveries = mutableListOf<Delivery>()

        fun fill(i: Int) {
            val c = caravans[i]
            val here = c.at ?: return
            val tile = state.tiles[here]
            val busy = caravans.withIndex().any { (j, other) -> j != i && other.from == here }
            if (c.load == 0 && tile.kind == SpiceContent.SOURCE && tile.owner == uid && !busy) {
                caravans[i] = c.copy(load = trader.capacity, from = here, route = here)
            }
        }

        fun step(i: Int, to: Int) {
            val c = caravans[i].copy(at = if (to == home) null else to)
            caravans[i] = c
            if (to == home && c.load > 0) {
                val spice = state.tiles[c.from!!].spice!!
                deliveries += Delivery(uid, c.from, spice, c.load)
                stock = add(stock, mapOf(spice to c.load))
                caravans[i] = c.copy(load = 0, from = null)
            }
        }

        for (m in moves) {
            if (m.path.size > trader.moves) return fail("pathTooLong")
            var at = state.positionOf(uid, caravans[m.caravan])
            for (square in m.path) {
                if (square !in SpiceContent.neighbours(at)) return fail("pathNotConnected")
                if (!passable(state, uid, square)) return fail("pathBlocked")
                step(m.caravan, square)
                at = square
            }
            fill(m.caravan)
        }

        val handMoved = moves.map { it.caravan }.toSet()
        for (i in caravans.indices) {
            val route = caravans[i].route ?: continue
            if (i in handMoved) continue
            if (caravans[i].load == 0 && caravans[i].at == route) fill(i)
            repeat(trader.moves) {
                val c = caravans[i]
                val goal = if (c.load > 0) home else route
                val next = path(state, uid, state.positionOf(uid, c), goal)?.firstOrNull() ?: return@repeat
                step(i, next)
                if (next == route) fill(i)
            }
        }

        val moved = trader.copy(stock = stock, caravans = caravans)
        val shown = state.lastDeliveries.filter { it.uid != uid } + deliveries
        return TurnOutcome(state.copy(traders = state.traders + (uid to moved), lastDeliveries = shown), emptyList())
    }

    fun play(state: SpiceState, uid: String, turn: SpiceTurn): TurnOutcome {
        if (state.complete) return fail("gameComplete")
        if (state.activePlayer() != uid) return fail("notActivePlayer")
        val moved = move(state, uid, turn.moves)
        val afterMoves = moved.state ?: return moved
        var trader = afterMoves.traders.getValue(uid)
        var tiles = afterMoves.tiles

        var cost = 0
        var kinds = 0
        when (turn.action) {
            SpiceContent.EXPLORE -> {
                val tile = tiles.getOrNull(turn.tile ?: -1) ?: return fail("tileOutOfRange")
                if (claimable(state, uid).none { it.id == tile.id }) return fail("tileNotClaimable")
                cost = claimCost(tile)
                tiles = reveal(tiles.map { if (it.id == tile.id) it.copy(owner = uid) else it }, tile.id)
            }
            SpiceContent.HIRE, SpiceContent.LOADS, SpiceContent.CAMELS -> {
                cost = upgradeCost(trader, turn.action) ?: return fail("upgradeMaxed")
                trader = when (turn.action) {
                    SpiceContent.HIRE -> trader.copy(caravans = trader.caravans + Caravan())
                    SpiceContent.LOADS -> trader.copy(loadLevel = trader.loadLevel + 1)
                    else -> trader.copy(camelLevel = trader.camelLevel + 1)
                }
            }
            SpiceContent.MONUMENT -> {
                cost = SpiceContent.monumentCost(trader.monuments)
                kinds = SpiceContent.monumentKinds(trader.monuments)
                trader = trader.copy(monuments = trader.monuments + 1)
            }
            SpiceContent.WAIT -> Unit
            else -> return fail("unknownAction")
        }

        val payment = turn.payment.filterValues { it != 0 }
        if (payment.values.any { it < 0 }) return fail("negativeUnits")
        if (payment.any { (spice, units) -> units > (trader.stock[spice] ?: 0) }) return fail("paymentNotInStock")
        if (cost == 0 && payment.isNotEmpty()) return fail("paymentNotOwed")
        if (value(payment) < cost) return fail("paymentTooSmall")
        if (payment.size < kinds) return fail("paymentNeedsMoreSpices")
        trader = trader.copy(stock = subtract(trader.stock, payment))

        var next = afterMoves.copy(tiles = tiles, traders = afterMoves.traders + (uid to trader))
        next = if (state.turnInHour == 0) next.copy(turnInHour = 1) else endHour(next)
        return TurnOutcome(next, emptyList())
    }

    private fun fail(error: String) = TurnOutcome(null, listOf(error))

    private fun reveal(tiles: List<Tile>, claimed: Int): List<Tile> {
        val shown = mutableSetOf<Int>()
        for (n in SpiceContent.neighbours(claimed)) {
            shown += n
            if (n == SpiceContent.OASIS) shown += SpiceContent.neighbours(n)
        }
        return tiles.map { if (it.id in shown && !it.faceUp) it.copy(faceUp = true) else it }
    }

    private fun endHour(state: SpiceState): SpiceState {
        var next = state.copy(hour = state.hour + 1, turnInHour = 0)
        if (next.hour > next.totalHours) {
            next = next.copy(complete = true, winner = winner(next))
        }
        return next
    }

    private fun winner(state: SpiceState): String? {
        val (a, b) = state.players
        val ta = state.traders.getValue(a)
        val tb = state.traders.getValue(b)
        val diff = compareValuesBy(ta, tb, { it.monuments }, { it.stockValue() })
        return when {
            diff > 0 -> a
            diff < 0 -> b
            else -> null
        }
    }

    private fun add(stock: Map<Spice, Int>, units: Map<Spice, Int>): Map<Spice, Int> =
        (stock.keys + units.keys).associateWith { (stock[it] ?: 0) + (units[it] ?: 0) }.filterValues { it != 0 }

    private fun subtract(stock: Map<Spice, Int>, units: Map<Spice, Int>): Map<Spice, Int> =
        add(stock, units.mapValues { -it.value })
}
