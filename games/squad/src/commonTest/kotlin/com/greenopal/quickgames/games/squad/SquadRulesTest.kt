package com.greenopal.quickgames.games.squad

import com.greenopal.quickgames.core.engine.EngineValidation
import com.greenopal.quickgames.core.engine.SeededRng
import com.greenopal.quickgames.core.model.PlayerRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SquadRulesTest {

    private val a = "a"
    private val b = "b"

    private fun unit(id: Int, owner: String, x: Int, y: Int, kind: String = "TROOPER", ap: Int? = null, health: Int? = null): SquadUnit {
        val k = SquadContent.kind(kind)
        return SquadUnit(id, owner, kind, "U$id", x, y, health ?: k.health, ap ?: k.ap, k.grenades)
    }

    private fun state(mode: String, vararg units: SquadUnit): SquadState =
        SquadDefinition.initialState(mode, listOf(a, b)).copy(
            units = units.toList(),
            remaining = listOf(a, b).associateWith { p -> units.count { it.owner == p } }
        )

    private fun play(state: SquadState, vararg orders: Order, seed: Long = 1): SquadState =
        SquadRules.play(state, state.activePlayer(), SquadTurn(orders.toList()), SeededRng(seed))

    private fun move(unit: Int, dir: Int) = Order(unit, OrderType.MOVE, dir = dir)

    @Test
    fun movingCostsApByDirectionAndTerrain() {
        val s = state(SquadContent.SKIRMISH, unit(0, a, 0, 8), unit(1, a, 3, 8), unit(9, b, 8, 0))
        val preview = SquadRules.preview(
            s, a,
            listOf(
                move(0, 3), // diagonal: 6
                move(0, 2), // (2,9) is a wall
                move(1, 2)  // onto rubble: 4 + 2
            )
        )
        val mover = preview.state.unit(0)!!
        assertEquals(1 to 9, mover.x to mover.y)
        assertEquals(36 - 6, mover.ap)
        assertEquals(mapOf(1 to "blocked"), preview.failed)
        assertEquals(36 - 6, preview.state.unit(1)!!.ap)
    }

    @Test
    fun theSergeantsSidearmIsBetterUpCloseAndWorseAtRange() {
        val grid = Grid(SquadContent.raidMap, emptyList())
        val sergeant = unit(0, a, 0, 8, kind = "SERGEANT")
        val trooper = unit(1, a, 0, 8)
        val near = unit(2, b, 2, 8)
        val far = unit(3, b, 8, 8)
        fun snap(shooter: SquadUnit, target: SquadUnit) = SquadRules.hitChance(grid, shooter, target, OrderType.SNAP)
        assertTrue(snap(sergeant, near) > snap(trooper, near))
        assertTrue(snap(sergeant, far) < snap(trooper, far))
        assertEquals(0, SquadRules.hitChance(grid, sergeant, near, OrderType.AUTO), "no auto fire")
        assertTrue(SquadRules.shotCost(sergeant, OrderType.SNAP)!! < SquadRules.shotCost(trooper, OrderType.SNAP)!!)
    }

    @Test
    fun visionIsAllRoundButWallsBlockIt() {
        val grid = Grid(SquadContent.skirmishMap, emptyList())
        assertFalse(Vision.clear(grid, 0, 1, 3, 1), "walls block sight")
        assertTrue(Vision.clear(grid, 0, 0, 5, 0), "rubble does not block sight")
        val north = unit(0, a, 8, 0)
        val south = unit(1, b, 8, 6)
        assertTrue(Vision.canTarget(grid, north, south))
        assertTrue(Vision.canTarget(grid, south, north), "sight works both ways")
    }

    @Test
    fun viewsHideEnemiesNobodyCanSee() {
        val hidden = state(SquadContent.SKIRMISH, unit(0, a, 0, 10), unit(1, b, 3, 10))
        val view = SquadRules.view(hidden, a)
        assertEquals(listOf(0), view.units.map { it.id })
        assertEquals(a, view.viewer)
        assertTrue(SquadRules.publicView(hidden).units.isEmpty())

        val seen = state(SquadContent.SKIRMISH, unit(0, a, 0, 8), unit(1, b, 0, 4))
        val enemy = SquadRules.view(seen, a).unit(1)
        assertNotNull(enemy)
        assertEquals(0, enemy.ap, "enemy AP is not shown")
    }

    @Test
    fun opportunityFireNeedsApLeft() {
        val watching = state(SquadContent.SKIRMISH, unit(0, a, 8, 6), unit(1, b, 8, 0))
        val after = play(watching, move(0, 0))
        val shot = after.events.single { it.kind == EventKind.SHOT }
        assertTrue(shot.reaction)
        assertEquals(1, shot.unit)
        assertEquals(after.unit(1)!!.stats.ap, after.unit(1)!!.ap, "watcher's AP is refilled for its own turn")

        val spent = state(SquadContent.SKIRMISH, unit(0, a, 8, 6), unit(1, b, 8, 0, ap = 0))
        assertTrue(play(spent, move(0, 0)).events.none { it.kind == EventKind.SHOT })
    }

    @Test
    fun aUnitHaltsWhenItSpotsANewEnemy() {
        val s = state(SquadContent.RAID, unit(0, a, 4, 9), unit(1, b, 4, 5, ap = 0))
        assertTrue(SquadRules.view(s, a).unit(1) == null)
        val after = play(s, move(0, 6), move(0, 0), move(0, 0), move(0, 6))
        val mover = after.unit(0)!!
        assertEquals(3 to 8, mover.x to mover.y, "stopped where the enemy came into view; later orders are dropped")
        assertEquals(1, after.events.count { it.kind == EventKind.HALT })
        assertTrue(SquadRules.view(after, a).unit(1) != null)
    }

    @Test
    fun aTurnCanBePlayedAnOrderAtATime() {
        val s = state(SquadContent.RAID, unit(0, a, 4, 9), unit(1, b, 4, 5, ap = 0))
        fun part(state: SquadState, vararg orders: Order, end: Boolean = false) =
            SquadRules.play(state, a, SquadTurn(orders.toList(), end = end), SeededRng(1))

        // The walk stops where the enemy comes into view, and the turn stays with the same player.
        val walked = part(s, move(0, 6), move(0, 0), move(0, 0))
        assertEquals(s.turn, walked.turn)
        assertEquals(3 to 8, walked.unit(0)!!.let { it.x to it.y })
        assertNotNull(SquadRules.view(walked, a).unit(1), "the enemy shows up straight away")
        assertEquals(0, walked.unit(1)!!.ap, "the opponent's AP is not refilled mid-turn")

        // Now they can shoot it in the same turn.
        val shot = part(walked, Order(0, OrderType.SNAP, target = 1))
        assertEquals(s.turn, shot.turn)
        assertTrue(shot.events.any { it.kind == EventKind.SHOT && !it.reaction && it.unit == 0 })
        assertTrue(shot.events.any { it.kind == EventKind.HALT }, "earlier events of the turn are kept")

        val ended = part(shot, end = true)
        assertEquals(s.turn + 1, ended.turn)
        assertEquals(ended.unit(1)!!.stats.ap, ended.unit(1)!!.ap)
        assertEquals(listOf("noOrders"), SquadRules.errors(s, a, SquadTurn(emptyList(), end = false)))
    }

    @Test
    fun ordersThatCannotRunAreSkippedAndTheRestContinue() {
        // The enemy at (3,10) is behind the walls at (2,9) and (2,10).
        val s = state(SquadContent.SKIRMISH, unit(0, a, 0, 8), unit(1, a, 3, 7), unit(2, b, 3, 10, ap = 0))
        val after = play(s, move(0, 3), move(0, 2), Order(0, OrderType.SNAP, target = 2), move(1, 0))
        val skips = after.events.filter { it.kind == EventKind.SKIP }.map { it.reason }
        assertEquals(listOf("blocked", "notInView"), skips)
        assertEquals(3 to 6, after.unit(1)!!.let { it.x to it.y })
    }

    @Test
    fun grenadesExplodeAtTheEndOfTheTurn() {
        val s = state(SquadContent.RAID, unit(0, a, 3, 9), unit(1, b, 3, 6, ap = 0))
        val after = play(s, Order(0, OrderType.THROW, x = 3, y = 6))
        assertEquals(0, after.unit(0)!!.grenades)
        val kinds = after.events.map { it.kind }
        assertTrue(kinds.indexOf(EventKind.BLAST) > kinds.indexOf(EventKind.THROW))
    }

    @Test
    fun eliminatingTheLastEnemyWinsTheSkirmish() {
        var kills = 0
        for (seed in 1L..20L) {
            val s = state(SquadContent.SKIRMISH, unit(0, a, 8, 6), unit(1, b, 8, 3, ap = 0, health = 1))
            val after = play(s, Order(0, OrderType.AIM, target = 1), seed = seed)
            if (!after.unit(1)!!.alive) {
                kills += 1
                assertTrue(after.complete)
                assertEquals(a, after.winner)
                assertEquals(SquadContent.KILL_POINTS, after.scores[a])
                assertEquals(0, after.remaining[b])
            }
        }
        assertTrue(kills > 10, "aimed shots at close range mostly hit")
    }

    @Test
    fun destroyingTwoCoresWinsTheRaid() {
        val s = state(SquadContent.RAID, unit(0, a, 3, 1), unit(1, a, 5, 1), unit(2, b, 0, 10, ap = 0))
        val after = play(s, Order(0, OrderType.SABOTAGE, dir = 6), Order(1, OrderType.SABOTAGE, dir = 6))
        assertEquals(2, after.cores.count { it.destroyed })
        assertTrue(after.complete)
        assertEquals(a, after.winner)
        assertEquals(SquadContent.RUBBLE, Grid(after).terrain(2, 1))
    }

    @Test
    fun defendersWinTheRaidWhenTimeRunsOut() {
        val s = state(SquadContent.RAID, unit(0, a, 0, 10), unit(1, b, 4, 3)).copy(turn = 23)
        assertEquals(b, s.activePlayer(), "the last turn belongs to the defender")
        val after = play(s)
        assertTrue(after.complete)
        assertEquals(b, after.winner)
    }

    @Test
    fun holdingTheCentreScores() {
        val s = state(SquadContent.SKIRMISH, unit(0, a, 4, 5), unit(1, b, 8, 0))
        val after = play(s)
        assertEquals(SquadContent.ZONE_POINTS, after.scores[a])
        val contested = play(state(SquadContent.SKIRMISH, unit(0, a, 4, 5), unit(1, b, 3, 4)))
        assertEquals(0, contested.scores[a])
    }

    @Test
    fun theOpponentNeverSeesHiddenEvents() {
        val s = state(SquadContent.SKIRMISH, unit(0, a, 0, 8), unit(1, b, 8, 0))
        val after = play(s, move(0, 0))
        assertTrue(after.events.any { it.kind == EventKind.MOVE })
        val bView = SquadRules.view(after, b)
        assertTrue(bView.events.none { it.kind == EventKind.MOVE })
        assertTrue(bView.units.none { it.owner == a })
        assertTrue(SquadRules.view(after, a).events.any { it.kind == EventKind.MOVE })
    }

    @Test
    fun routesFindTheCheapestPath() {
        val s = state(SquadContent.SKIRMISH, unit(0, a, 1, 10), unit(1, b, 8, 0))
        val route = SquadRules.route(s, s.unit(0)!!, 1, 8)
        assertNotNull(route)
        assertEquals(listOf(0, 0), route.dirs)
        assertEquals(8, route.cost)
        val preview = SquadRules.preview(s, a, route.dirs.map { move(0, it) })
        assertEquals(36 - route.cost, preview.state.unit(0)!!.ap)
        assertNull(SquadRules.route(s, s.unit(0)!!, 2, 9), "walls can't be entered")
    }

    @Test
    fun engineValidatesOwnershipAndBuildsViews() {
        val players = listOf(PlayerRef(a, "A", 0), PlayerRef(b, "B", 1))
        val config = SquadDefinition.configJson(SquadContent.RAID)
        val json = SquadDefinition.initialStateJson(config, players, 7)
        val initial = SquadEngine.decode(json)
        assertEquals(SquadContent.RAID, initial.mode)
        assertEquals(4, initial.remaining[a])
        assertEquals(3, initial.remaining[b])

        val wrong = SquadJson.json.encodeToString(SquadTurn(listOf(move(4, 0))))
        assertEquals(EngineValidation.Invalid(listOf("notYourUnit")), SquadEngine.validate(json, wrong, a, config))
        assertTrue(SquadEngine.validate(json, "{", a, config) is EngineValidation.Invalid)

        val view = SquadEngine.decode(SquadDefinition.playerStateJson(json, b))
        assertTrue(view.units.all { it.owner == b || view.viewer == b })
        assertTrue(SquadEngine.decode(SquadDefinition.publicStateJson(json)).units.isEmpty())
    }
}
