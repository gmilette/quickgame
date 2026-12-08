package com.greenopal.quickgames.games.spiceroad

import com.greenopal.quickgames.core.engine.LocalMatch
import com.greenopal.quickgames.core.model.GameStatus
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpicePracticeTest {

    @Test
    fun practiceBotPlaysEveryLengthToTheEnd() {
        for (variant in SpiceRoadDefinition.configVariants) {
            for (seed in 1L..5L) {
                val match = LocalMatch(SpiceRoadDefinition, variant, listOf("me" to "Me", "bot" to "Bot"), Random(seed))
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
