package com.greenopal.quickgames.games.spiceroad

import com.greenopal.quickgames.core.engine.EngineValidation
import com.greenopal.quickgames.core.model.GameStatus
import com.greenopal.quickgames.core.model.PlayerRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpiceEngineTest {

    private val players = listOf(PlayerRef("a", "A", 0), PlayerRef("b", "B", 1))
    private val balanced = BotStyle("balanced")

    private fun start(seed: Long, variant: String = "hours12"): SpiceState {
        val config = SpiceRoadDefinition.configJson(variant)
        return SpiceEngine.decode(SpiceRoadDefinition.initialStateJson(config, players, seed))
    }

    private fun play(state: SpiceState, uid: String, turn: SpiceTurn): SpiceState {
        val outcome = SpiceRules.play(state, uid, turn)
        return assertNotNull(outcome.state, "rejected: ${outcome.errors}")
    }

    @Test
    fun layoutHasTheRightSpicesOnEachSide() {
        for (seed in 1L..50L) {
            val tiles = start(seed).tiles
            val sources = tiles.filter { it.kind == SpiceContent.SOURCE }
            assertEquals(22, sources.size)
            val sideA = sources.filter { SpiceContent.x(it.id) + SpiceContent.y(it.id) < 4 }.map { it.spice!! }
            val sideB = sources.filter { SpiceContent.x(it.id) + SpiceContent.y(it.id) > 4 }.map { it.spice!! }
            assertEquals(sideA.filter { !it.royal }.sorted(), sideB.filter { !it.royal }.sorted())
            assertEquals(Spice.SAFFRON, tiles[SpiceContent.ROYAL_A].spice)
            assertEquals(Spice.FRANKINCENSE, tiles[SpiceContent.ROYAL_B].spice)
            assertEquals(4, sources.count { it.spice!!.price == 8 })
        }
    }

    @Test
    fun botGamesRunToTheFinalHourThroughTheEngine() {
        for (variant in SpiceRoadDefinition.configVariants) {
            val config = SpiceRoadDefinition.configJson(variant)
            for (seed in 1L..30L) {
                var stateJson = SpiceRoadDefinition.initialStateJson(config, players, seed)
                var status = GameStatus.ACTIVE
                var turns = 0
                while (status == GameStatus.ACTIVE) {
                    val uid = SpiceEngine.activePlayer(stateJson, config)
                    val turn = SpiceJson.json.encodeToString(SpiceBot.turn(SpiceEngine.decode(stateJson), uid, balanced))
                    assertIs<EngineValidation.Valid>(SpiceEngine.validate(stateJson, turn, uid, config), "seed $seed turn $turns")
                    val result = SpiceEngine.apply(stateJson, turn, uid, seed, config)
                    stateJson = result.stateJson
                    status = result.status
                    turns += 1
                }
                val hours = SpiceEngine.decode(stateJson).totalHours
                assertEquals(hours * 2, turns)
            }
        }
    }

    @Test
    fun turnOrderSnakesEachHour() {
        var state = start(1)
        val order = mutableListOf<String>()
        repeat(6) {
            val uid = state.activePlayer()
            order += uid
            state = play(state, uid, SpiceTurn(SpiceContent.WAIT))
        }
        assertEquals(listOf("a", "b", "b", "a", "a", "b"), order)
    }

    /** Plays [turn] for a and a wait for b, keeping to the snake order. */
    private fun hour(state: SpiceState, turn: SpiceTurn): SpiceState {
        var next = state
        for (uid in listOf(next.activePlayer(), next.opponentOf(next.activePlayer()))) {
            next = play(next, uid, if (uid == "a") turn else SpiceTurn(SpiceContent.WAIT))
        }
        return next
    }

    private fun stock(state: SpiceState) = state.traders.getValue("a").stock.values.sum()

    @Test
    fun aHandMovedCaravanFillsUpThenRunsANearTileEveryTurn() {
        var state = hour(start(3), SpiceTurn(SpiceContent.EXPLORE, tile = 1))
        state = hour(state, SpiceTurn(SpiceContent.WAIT, moves = listOf(CaravanMove(0, listOf(1)))))
        val caravan = state.traders.getValue("a").caravans.single()
        assertEquals(Caravan(at = 1, load = SpiceContent.START_CAPACITY, from = 1, route = 1), caravan)
        assertEquals(0, stock(state))

        // From here it runs on its own: home to unload and straight back out, every turn.
        state = hour(state, SpiceTurn(SpiceContent.WAIT))
        assertEquals(SpiceContent.START_CAPACITY, stock(state))
        state = hour(state, SpiceTurn(SpiceContent.WAIT))
        assertEquals(2 * SpiceContent.START_CAPACITY, stock(state))
        assertEquals(1, state.traders.getValue("a").caravans.single().at)
    }

    @Test
    fun spiceBroughtHomeCanBeSpentTheSameTurn() {
        var state = hour(start(3), SpiceTurn(SpiceContent.EXPLORE, tile = 1))
        state = hour(state, SpiceTurn(SpiceContent.WAIT, moves = listOf(CaravanMove(0, listOf(1)))))
        // Holding 3 of the spice, the first monument (cost 6) is only affordable once the caravan's 3 are home.
        val spice = state.tiles[1].spice!!
        val a = state.traders.getValue("a")
        state = state.copy(traders = state.traders + ("a" to a.copy(stock = mapOf(spice to 3))))
        val build = SpiceTurn(SpiceContent.MONUMENT, payment = mapOf(spice to 6))
        assertEquals(listOf("paymentNotInStock"), SpiceRules.play(state, "a", build.copy(moves = listOf(CaravanMove(0, emptyList())))).errors)
        val built = hour(state, build.copy(moves = listOf(CaravanMove(0, listOf(0)))))
        assertEquals(1, built.traders.getValue("a").monuments)
    }

    @Test
    fun handMovesMustBeConnectedUnblockedAndWithinRange() {
        val base = start(3)
        val state = base.copy(tiles = base.tiles.map { if (it.id == 5) it.copy(owner = "b") else it })
        fun errors(vararg moves: CaravanMove) =
            SpiceRules.play(state, "a", SpiceTurn(SpiceContent.WAIT, moves = moves.toList())).errors
        assertEquals(listOf("pathNotConnected"), errors(CaravanMove(0, listOf(2))))
        assertEquals(listOf("pathBlocked"), errors(CaravanMove(0, listOf(5))))
        assertEquals(listOf("pathTooLong"), errors(CaravanMove(0, listOf(1, 2, 3))))
        assertEquals(listOf("unknownCaravan"), errors(CaravanMove(1, listOf(1))))
        assertEquals(listOf("caravanMovedTwice"), errors(CaravanMove(0, listOf(1)), CaravanMove(0, emptyList())))
    }

    @Test
    fun aCaravanOnlyFillsAtTheEndOfItsMoveAndNotFromATileAnotherCaravanIsCarryingFrom() {
        val base = start(3)
        val owned = base.tiles.map { if (it.id == 1 || it.id == 2) it.copy(owner = "a") else it }
        val trader = Trader(caravans = listOf(Caravan(at = 2, load = 3, from = 2, route = 2), Caravan()))
        val state = base.copy(tiles = owned, traders = base.traders + ("a" to trader))
        val moved = assertNotNull(SpiceRules.move(state, "a", listOf(CaravanMove(1, listOf(1, 2)))).state)
        val second = moved.traders.getValue("a").caravans[1]
        assertEquals(Caravan(at = 2), second)
    }

    @Test
    fun movesAndUpgradesSetRunTimes() {
        val state = start(3)
        assertEquals(3.0, SpiceRules.runTurns(state, "a", SpiceContent.ROYAL_A))
        val camels = state.copy(traders = state.traders + ("a" to Trader(camelLevel = 1)))
        assertEquals(2.0, SpiceRules.runTurns(camels, "a", SpiceContent.ROYAL_A))
    }

    @Test
    fun royalTileIsReservedAndCostsATribute() {
        var state = start(4)
        state = play(state, "a", SpiceTurn(SpiceContent.EXPLORE, tile = 1))
        state = play(state, "b", SpiceTurn(SpiceContent.WAIT))
        state = play(state, "b", SpiceTurn(SpiceContent.WAIT))
        state = play(state, "a", SpiceTurn(SpiceContent.EXPLORE, tile = 2))
        assertTrue(SpiceRules.claimable(state, "a").any { it.id == SpiceContent.ROYAL_A })
        assertEquals(
            listOf("paymentTooSmall"),
            SpiceRules.play(state, "a", SpiceTurn(SpiceContent.EXPLORE, tile = SpiceContent.ROYAL_A)).errors
        )
        assertTrue(SpiceRules.claimable(state, "b").none { it.id == SpiceContent.ROYAL_A })
    }

    @Test
    fun enemyTilesLengthenOrCutARoute() {
        val base = start(5)
        fun own(state: SpiceState, uid: String, vararg ids: Int) =
            state.copy(tiles = state.tiles.map { if (it.id in ids) it.copy(owner = uid) else it })
        assertEquals(3, SpiceRules.routeLength(base, "a", 3))
        assertEquals(5, SpiceRules.routeLength(own(base, "b", 2), "a", 3))
        assertNull(SpiceRules.routeLength(own(base, "b", 1, 5), "a", 3))
    }

    @Test
    fun monumentPaymentNeedsEnoughValueAndVariety() {
        val base = start(6)
        fun with(stock: Map<Spice, Int>, monuments: Int) =
            base.copy(traders = base.traders + ("a" to Trader(stock = stock, monuments = monuments)))
        val rich = mapOf(Spice.SAFFRON to 2, Spice.PEPPER to 3)
        assertEquals(
            listOf("paymentNeedsMoreSpices"),
            SpiceRules.play(with(rich, 1), "a", SpiceTurn(SpiceContent.MONUMENT, payment = mapOf(Spice.SAFFRON to 2))).errors
        )
        val built = play(
            with(rich, 1), "a",
            SpiceTurn(SpiceContent.MONUMENT, payment = mapOf(Spice.SAFFRON to 1, Spice.PEPPER to 2))
        )
        assertEquals(2, built.traders.getValue("a").monuments)
        assertEquals(mapOf(Spice.SAFFRON to 1, Spice.PEPPER to 1), built.traders.getValue("a").stock)
    }

    @Test
    fun publicStateHidesFaceDownSpices() {
        val config = SpiceRoadDefinition.configJson("hours12")
        val full = SpiceRoadDefinition.initialStateJson(config, players, 8)
        val public = SpiceEngine.decode(SpiceRoadDefinition.publicStateJson(full))
        assertTrue(public.tiles.filter { !it.faceUp }.all { it.spice == null })
        assertTrue(public.tiles.filter { it.faceUp && it.kind == SpiceContent.SOURCE }.all { it.spice != null })
    }
}
