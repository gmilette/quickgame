package com.greenopal.quickgames.games.squad

import com.greenopal.quickgames.core.engine.LocalMatch
import com.greenopal.quickgames.core.model.GameStatus
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SquadPracticeTest {

    @Test
    fun practiceBotPlaysEveryModeToTheEnd() {
        for (variant in SquadDefinition.configVariants) {
            for (seed in 1L..5L) {
                val match = LocalMatch(SquadDefinition, variant, listOf("me" to "Me", "bot" to "Bot"), Random(seed))
                var turns = 0
                while (match.status == GameStatus.ACTIVE && turns < 500) {
                    val active = match.activePlayerId!!
                    assertTrue(match.playBot(active), "$variant seed $seed: bot turn rejected on turn $turns")
                    turns += 1
                }
                assertEquals(GameStatus.COMPLETE, match.status, "$variant seed $seed did not finish")
            }
        }
    }
}
