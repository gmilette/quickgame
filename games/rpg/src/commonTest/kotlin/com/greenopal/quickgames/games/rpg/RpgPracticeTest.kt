package com.greenopal.quickgames.games.rpg

import com.greenopal.quickgames.core.engine.LocalMatch
import com.greenopal.quickgames.core.engine.SeededRng
import com.greenopal.quickgames.core.model.GameStatus
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RpgPracticeTest {

    private fun newMatch(seed: Long, size: MapSize) =
        LocalMatch(RpgDefinition, size.id, listOf("me" to "Me", "bot" to "Bot"), Random(seed))

    private fun stateOf(match: LocalMatch): RpgState = RpgJson.json.decodeFromString(match.stateJson)

    @Test
    fun practiceBotPlaysToTheEnd() {
        for (size in MapSize.entries) for (seed in 1L..5L) {
            val match = newMatch(seed, size)
            while (match.status == GameStatus.ACTIVE) {
                assertTrue(match.playBot(match.activePlayerId!!), "seed $seed: bot turn rejected on turn ${match.round}")
            }
            assertEquals(GameStatus.COMPLETE, match.status, "seed $seed did not finish")
            assertTrue(match.round <= size.turns, "seed $seed took ${match.round} turns")
            assertNotNull(match.winnerUid, "seed $seed has no winner")
        }
    }

    /** Two bots should race to the castle, usually take it in time, and have even odds whoever goes first. */
    @Test
    fun botGamesOnSmallMapsAreARaceForTheCastle() = assertGoodRace(MapSize.SMALL)

    @Test
    fun botGamesOnMediumMapsAreARaceForTheCastle() = assertGoodRace(MapSize.MEDIUM)

    @Test
    fun botGamesOnLargeMapsAreARaceForTheCastle() = assertGoodRace(MapSize.LARGE)

    private fun assertGoodRace(size: MapSize) {
        val games = 200
        var castleTaken = 0
        var firstPlayerWins = 0
        var holderWins = 0
        var turns = 0
        var levels = 0
        var rests = 0
        var assaults = 0
        var assaultsLost = 0
        for (seed in 1L..games.toLong()) {
            val match = newMatch(seed, size)
            while (match.status == GameStatus.ACTIVE) match.playBot(match.activePlayerId!!)
            val state = stateOf(match)
            val holder = assertNotNull(state.finalBattle).castleHolder
            if (holder != null) castleTaken += 1
            if (holder != null && holder == state.winner) holderWins += 1
            if (state.winner == state.draftOrder[0]) firstPlayerWins += 1
            turns += match.round
            levels += state.heroes.values.sumOf { it.level }
            rests += match.round - state.encounters.size
            val atCastle = state.encounters.filter { it.placeId == state.castle.id }
            assaults += atCastle.size
            assaultsLost += atCastle.count { !it.won }
        }
        val summary = "${size.id}: castle taken $castleTaken, lost $assaultsLost of $assaults assaults, holder won $holderWins, first player won $firstPlayerWins of $games; " +
            "${turns / games.toDouble()} turns, level ${levels / 2.0 / games}, ${rests / games.toDouble()} rests"
        println("RPG bot games: $summary")
        assertTrue(castleTaken * 100 >= games * 65, summary)
        // Attacking the castle should be a real gamble, neither safe nor hopeless.
        assertTrue(assaultsLost * 100 in assaults * 30..assaults * 60, summary)
        // Bots only take the castle when they expect to win the battle it starts, so this is high.
        assertTrue(holderWins * 100 >= castleTaken * 60, summary)
        assertTrue(firstPlayerWins * 100 in games * 40..games * 60, summary)
        assertTrue(turns in games * size.turns * 6 / 10..games * size.turns * 95 / 100, summary)
    }

    @Test
    fun practiceBotUsuallyBeatsRandomPlay() {
        val games = 40
        var botWins = 0
        for (seed in 1L..games.toLong()) {
            val rng = SeededRng(seed * 104729 + 7)
            val match = newMatch(seed, MapSize.entries[(seed % MapSize.entries.size).toInt()])
            while (match.status == GameStatus.ACTIVE) {
                val active = match.activePlayerId!!
                if (active == "bot") {
                    assertTrue(match.playBot(active), "seed $seed: bot turn rejected")
                } else {
                    assertEquals(emptyList(), match.submit(active, randomTurn(stateOf(match), active, rng)))
                }
            }
            assertEquals(GameStatus.COMPLETE, match.status)
            if (match.winnerUid == "bot") botWins += 1
        }
        assertTrue(botWins * 10 >= games * 8, "bot won only $botWins of $games against random play")
    }
}

/** A legal turn picked at random. */
internal fun randomTurn(state: RpgState, uid: String, rng: SeededRng): String {
    val hero = state.heroes.getValue(uid)
    val moves = state.movesFor(uid)
    val boons = hero.pendingOffers.map { it[rng.nextInt(it.size)] }
    val loot = if (hero.pendingLoot == null) null else if (rng.nextInt(2) == 0) "EQUIP" else "CONVERT"
    return RpgJson.json.encodeToString(HuntTurn(moves[rng.nextInt(moves.size)], boons, loot))
}
