package com.greenopal.quickgames.games.homestead

import com.greenopal.quickgames.core.engine.LocalMatch
import com.greenopal.quickgames.core.model.GameStatus
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class HomesteadPracticeTest {

    private fun decode(stateJson: String): HomesteadState = HomesteadJson.json.decodeFromString(stateJson)

    /** Each submission is one action, so a game is a few hundred submissions at most. */
    private val submissionCap = 2000

    @Test
    fun practiceBotPlaysBothSeatsToTheEnd() {
        for (variant in HomesteadDefinition.configVariants) {
            for (seed in 1L..20L) {
                val match = LocalMatch(HomesteadDefinition, variant, listOf("me" to "Me", "bot" to "Bot"), Random(seed))
                var submissions = 0
                while (match.status == GameStatus.ACTIVE && submissions < submissionCap) {
                    val active = match.activePlayerId!!
                    assertTrue(match.playBot(active), "$variant seed $seed: bot action rejected on submission $submissions")
                    submissions += 1
                }
                assertEquals(GameStatus.COMPLETE, match.status, "$variant seed $seed did not finish")
                val state = decode(match.stateJson)
                val winner = assertNotNull(match.winnerUid)
                assertTrue(Rules.victoryPoints(state, winner) >= Limits.WIN_VP, "seed $seed: winner short of target")
                assertTrue(state.turn < 200, "seed $seed took ${state.turn} turns")
            }
        }
    }

    @Test
    fun practiceBotBeatsAnOpponentThatNeverBuilds() {
        for (seed in 1L..10L) {
            val match = LocalMatch(HomesteadDefinition, "standard", listOf("me" to "Me", "bot" to "Bot"), Random(seed))
            var submissions = 0
            while (match.status == GameStatus.ACTIVE && submissions < submissionCap) {
                val active = match.activePlayerId!!
                val setup = decode(match.stateJson).phase == Phase.SETUP
                if (active == "bot" || setup) {
                    assertTrue(match.playBot(active), "seed $seed: bot action rejected")
                } else {
                    assertEquals(emptyList(), match.submit(active, HomesteadJson.json.encodeToString(Action(ActionType.END_TURN))))
                }
                submissions += 1
            }
            assertEquals(GameStatus.COMPLETE, match.status, "seed $seed did not finish")
            assertEquals("bot", match.winnerUid, "seed $seed")
        }
    }
}
