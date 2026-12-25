package com.greenopal.quickgames.games.squad

import com.greenopal.quickgames.core.engine.SeededRng
import com.greenopal.quickgames.core.engine.seedForRound
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Bot-vs-bot games through the same views the players get, to check that games end and to see
 * how balanced each mode is. Prints a report; only fails if a game breaks.
 */
class SquadSimulation {

    private val games = 300
    private val players = listOf("a", "b")

    private class Result(val winner: String?, val turns: Int, val kills: Int, val cores: Int)

    /** Totals per unit kind, to see which kinds pull their weight. */
    private class KindStats {
        var units = 0
        var survived = 0
        var damage = 0
        var kills = 0
        var shots = 0
        var hits = 0
        var melees = 0
    }

    private fun playGame(
        mode: String,
        seed: Long,
        first: SquadBot,
        second: SquadBot,
        stats: MutableMap<String, KindStats>? = null
    ): Result {
        var state = SquadDefinition.initialState(mode, players)
        while (!state.complete) {
            val uid = state.activePlayer()
            val bot = if (uid == "a") first else second
            val turn = bot.turn(SquadRules.view(state, uid), uid)
            assertTrue(SquadRules.errors(state, uid, turn).isEmpty(), "bot sent an invalid turn")
            val played = state.turn
            state = SquadRules.play(state, uid, turn, SeededRng(seedForRound(seed, state.turn)))
            if (stats != null) tally(state, state.events.filter { it.turn == played }, stats)
        }
        if (stats != null) {
            for (u in state.units) {
                val k = stats.getOrPut(u.kind) { KindStats() }
                k.units += 1
                if (u.alive) k.survived += 1
            }
        }
        val kills = state.units.count { !it.alive }
        return Result(state.winner, state.turn, kills, state.cores.count { it.destroyed })
    }

    /** Credits damage and kills to the kind of unit that dealt them. Grenades count for the thrower. */
    private fun tally(state: SquadState, events: List<Event>, stats: MutableMap<String, KindStats>) {
        fun kindOf(id: Int) = state.units.first { it.id == id }.kind
        var lastDealer: Int? = null
        var thrower: Int? = null
        for (e in events) {
            when (e.kind) {
                EventKind.SHOT, EventKind.MELEE -> {
                    val k = stats.getOrPut(kindOf(e.unit)) { KindStats() }
                    if (e.kind == EventKind.SHOT) k.shots += 1 else k.melees += 1
                    if (e.hit) k.hits += if (e.kind == EventKind.SHOT) 1 else 0
                    k.damage += e.damage
                    if (e.damage > 0) lastDealer = e.unit
                }
                EventKind.THROW -> thrower = e.unit
                EventKind.HURT -> thrower?.let {
                    stats.getOrPut(kindOf(it)) { KindStats() }.damage += e.damage
                    lastDealer = it
                }
                EventKind.KILL -> lastDealer?.let { stats.getOrPut(kindOf(it)) { KindStats() }.kills += 1 }
            }
        }
    }

    private fun kindReport(mode: String, bot: SquadBot) {
        val stats = mutableMapOf<String, KindStats>()
        repeat(games) { playGame(mode, (it + 1).toLong() * 7919, bot, bot, stats) }
        println("$mode per kind (${bot.name} both sides), per unit per game:")
        for ((kind, k) in stats.entries.sortedBy { it.key }) {
            println(
                "  %-9s damage %5.1f  kills %.2f  survived %3d%%  hit rate %3d%%  shots %4.1f  melee %4.1f".format(
                    kind, k.damage.toDouble() / k.units, k.kills.toDouble() / k.units,
                    k.survived * 100 / k.units, if (k.shots == 0) 0 else k.hits * 100 / k.shots,
                    k.shots.toDouble() / k.units, k.melees.toDouble() / k.units
                )
            )
        }
    }

    private fun report(mode: String, first: SquadBot, second: SquadBot) {
        val results = (1..games).map { playGame(mode, it.toLong() * 7919, first, second) }
        val aWins = results.count { it.winner == "a" }
        val bWins = results.count { it.winner == "b" }
        val draws = results.count { it.winner == null }
        val turns = results.map { it.turns }.sorted()
        val timeouts = results.count { it.turns >= SquadContent.ROUNDS * 2 }
        println(
            "$mode ${first.name} vs ${second.name}: a ${pct(aWins)} b ${pct(bWins)} draw ${pct(draws)} | " +
                "median turns ${turns[turns.size / 2]}, ran out of time ${pct(timeouts)} | " +
                "avg kills ${"%.1f".format(results.map { it.kills }.average())}" +
                if (mode == SquadContent.RAID) ", avg cores ${"%.2f".format(results.map { it.cores }.average())}" else ""
        )
    }

    private fun pct(n: Int): String = "${n * 100 / games}%"

    @Test
    fun simulate() {
        val steady = SquadBot("steady")
        val rushing = SquadBot("rushing", reserve = 0.0)
        val cautious = SquadBot("cautious", reserve = 0.5)
        val noGrenades = SquadBot("noGrenades", grenades = false)
        println("== squad simulation, $games games each")
        report(SquadContent.SKIRMISH, steady, steady)
        report(SquadContent.SKIRMISH, rushing, cautious)
        report(SquadContent.SKIRMISH, cautious, rushing)
        report(SquadContent.SKIRMISH, steady, noGrenades)
        report(SquadContent.RAID, steady, steady)
        report(SquadContent.RAID, rushing, steady)
        report(SquadContent.RAID, cautious, steady)
        kindReport(SquadContent.SKIRMISH, steady)
        kindReport(SquadContent.RAID, steady)
    }
}
