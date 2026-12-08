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

    @Test
    fun practiceBotPlaysToTheEnd() {
        for (variant in RpgDefinition.configVariants) {
            for (seed in 1L..10L) {
                val match = LocalMatch(RpgDefinition, variant, listOf("me" to "Me", "bot" to "Bot"), Random(seed))
                var turns = 0
                while (match.status == GameStatus.ACTIVE && turns < RpgContent.TOTAL_PICKS + 5) {
                    val active = match.activePlayerId!!
                    assertTrue(match.playBot(active), "$variant seed $seed: bot turn rejected on turn $turns")
                    turns += 1
                }
                assertEquals(GameStatus.COMPLETE, match.status, "$variant seed $seed did not finish")
                assertEquals(RpgContent.TOTAL_PICKS, turns, "$variant seed $seed took $turns picks")
                assertNotNull(match.winnerUid, "$variant seed $seed has no winner")
            }
        }
    }

    @Test
    fun practiceBotUsuallyBeatsRandomPlay() {
        val games = 40
        var botWins = 0
        for (seed in 1L..games.toLong()) {
            val rng = SeededRng(seed * 104729 + 7)
            val match = LocalMatch(RpgDefinition, "standard", listOf("me" to "Me", "bot" to "Bot"), Random(seed))
            while (match.status == GameStatus.ACTIVE) {
                val active = match.activePlayerId!!
                if (active == "bot") {
                    assertTrue(match.playBot(active), "seed $seed: bot turn rejected")
                } else {
                    val state = RpgJson.json.decodeFromString<RpgState>(match.viewFor(active))
                    assertEquals(emptyList(), match.submit(active, randomTurn(state, active, rng)))
                }
            }
            assertEquals(GameStatus.COMPLETE, match.status)
            if (match.winnerUid == "bot") botWins += 1
        }
        assertTrue(botWins * 10 >= games * 7, "bot won only $botWins of $games against random play")
    }

    private fun randomTurn(state: RpgState, uid: String, rng: SeededRng): String {
        val hero = state.heroes.getValue(uid)
        val open = state.squares.filter { it.claimedBy == null }
        val square = open[rng.nextInt(open.size)].id
        val boons = hero.pendingOffers.map { it[rng.nextInt(it.size)] }
        val loot = if (hero.pendingLoot == null) null else if (rng.nextInt(2) == 0) "EQUIP" else "CONVERT"
        return RpgJson.json.encodeToString(HuntTurn(square, boons, loot))
    }
}
