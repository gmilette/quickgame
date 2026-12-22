package com.greenopal.quickgames.games.rpg

import com.greenopal.quickgames.core.engine.EngineValidation
import com.greenopal.quickgames.core.engine.SeededRng
import com.greenopal.quickgames.core.model.GameStatus
import com.greenopal.quickgames.core.model.PlayerRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RpgEngineTest {

    private val players = listOf(PlayerRef("a", "A", 0), PlayerRef("b", "B", 1))
    private val config = RpgDefinition.configJson("standard")

    private fun decode(stateJson: String): RpgState = RpgJson.json.decodeFromString(stateJson)

    private fun initial(seed: Long): RpgState = decode(RpgDefinition.initialStateJson(config, players, seed))

    private fun errors(state: RpgState, turn: String, uid: String): List<String> =
        when (val result = RpgEngine.validate(RpgJson.json.encodeToString(state), turn, uid, config)) {
            is EngineValidation.Invalid -> result.errors
            EngineValidation.Valid -> emptyList()
        }

    private fun move(state: RpgState, uid: String, to: Int, seed: Long = 9L): RpgState {
        val turn = RpgJson.json.encodeToString(HuntTurn(to))
        assertEquals(emptyList(), errors(state, turn, uid))
        return decode(RpgEngine.apply(RpgJson.json.encodeToString(state), turn, uid, seed, config).stateJson)
    }

    private fun RpgState.withHero(uid: String, change: (Hero) -> Hero) =
        copy(heroes = heroes + (uid to change(heroes.getValue(uid))))

    /** Strong enough to beat anything. */
    private fun champion(hero: Hero) = hero.copy(attack = 200, defense = 200, hp = 500, maxHp = 500)

    private fun playRandomGame(seed: Long): Pair<RpgState, List<String>> {
        val rng = SeededRng(seed * 7919 + 13)
        var stateJson = RpgDefinition.initialStateJson(config, players, seed)
        val trace = mutableListOf(stateJson)
        var status = GameStatus.ACTIVE
        var turns = 0
        while (status == GameStatus.ACTIVE) {
            val state = decode(stateJson)
            val uid = RpgEngine.activePlayer(stateJson, config)
            val turn = randomTurn(state, uid, rng)
            assertIs<EngineValidation.Valid>(RpgEngine.validate(stateJson, turn, uid, config), "seed $seed turn $turns")
            val result = RpgEngine.apply(stateJson, turn, uid, seed + turns * 31L, config)
            stateJson = result.stateJson
            status = result.status
            trace += stateJson
            turns += 1
            assertTrue(turns <= RpgContent.TOTAL_PICKS, "game ran past ${RpgContent.TOTAL_PICKS} turns")
        }
        return decode(stateJson) to trace
    }

    @Test
    fun theWorldIsTheSameJourneyFromBothEnds() {
        val layouts = mutableSetOf<Set<Road>>()
        for (seed in 1L..100L) {
            val state = initial(seed)
            assertEquals(RpgWorld.sites.size, state.places.size)
            assertEquals(4, state.places[RpgWorld.CASTLE].tier)
            assertTrue(RpgWorld.homes.all { state.places[it].guard() == null })
            for (place in state.places) assertEquals(place.tier, state.places[RpgWorld.mirror(place.id)].tier)

            val pairs = state.roads.map { setOf(it.a, it.b) }.toSet()
            assertEquals(state.roads.size, pairs.size, "seed $seed has a road twice")
            assertEquals(pairs, pairs.map { road -> road.map { RpgWorld.mirror(it) }.toSet() }.toSet())
            assertTrue(state.places.all { RpgWorld.neighbours(state.roads, it.id).size >= 2 }, "seed $seed has a dead end")
            val distances = RpgWorld.homes.map { RpgWorld.distances(state.roads, it) }
            assertTrue(distances.all { it.size == state.places.size }, "seed $seed has places cut off")
            assertTrue(distances.all { it.getValue(RpgWorld.CASTLE) in 4..5 }, "seed $seed castle distance")
            layouts += state.roads.toSet()
        }
        assertTrue(layouts.size > 20, "only ${layouts.size} road layouts in 100 games")
    }

    @Test
    fun heroesStartAtOppositeVillagesAndTakeTurnsInSnakeOrder() {
        val state = initial(1L)
        assertEquals(mapOf("a" to RpgWorld.homes[0], "b" to RpgWorld.homes[1]), state.positions)
        assertEquals(listOf("a", "b", "b", "a", "a", "b", "b", "a"), state.draftOrder.take(8))
        assertEquals(RpgContent.TOTAL_PICKS / 2, state.turnsLeft("a"))
    }

    @Test
    fun randomGamesAlwaysFinishWithAWinner() {
        for (seed in 1L..200L) {
            val (state, _) = playRandomGame(seed)
            assertEquals("complete", state.phase)
            assertNotNull(state.winner)
            val final = assertNotNull(state.finalBattle)
            assertTrue(state.pickIndex == RpgContent.TOTAL_PICKS || final.castleHolder != null)
            for (hero in state.heroes.values) {
                assertTrue(hero.pendingOffers.isEmpty() && hero.pendingLoot == null)
                assertTrue(hero.hp <= hero.maxHp)
            }
        }
    }

    @Test
    fun sameSeedsReplayIdentically() {
        for (seed in 1L..20L) {
            assertEquals(playRandomGame(seed).second, playRandomGame(seed).second)
        }
    }

    @Test
    fun rejectsBadTurns() {
        val state = initial(5L)
        val open = state.movesFor("a").first()
        assertEquals(listOf("malformedSubmission"), errors(state, """{"nope":1}""", "a"))
        assertEquals(listOf("notActivePlayer"), errors(state, """{"placeId":${state.movesFor("b").first()}}""", "b"))
        assertEquals(listOf("placeOutOfRange"), errors(state, """{"placeId":99}""", "a"))
        assertEquals(listOf("noRoadThere"), errors(state, """{"placeId":${RpgWorld.CASTLE}}""", "a"))
        assertEquals(listOf("noRoadThere"), errors(state, """{"placeId":${RpgWorld.homes[0]}}""", "a"))
        assertEquals(listOf("boonChoicesNotOwed"), errors(state, """{"placeId":$open,"boonChoices":["MIGHT"]}""", "a"))
        assertEquals(listOf("noLootPending"), errors(state, """{"placeId":$open,"lootDecision":"EQUIP"}""", "a"))
    }

    @Test
    fun beatingAMonsterMovesTheHeroIn() {
        val start = initial(3L).withHero("a", ::champion)
        val to = start.movesFor("a").first()
        val state = move(start, "a", to)
        assertEquals(true, assertNotNull(state.lastEncounter).won)
        assertEquals(to, state.positions["a"])
        assertEquals("a", state.places[to].clearedBy)
        assertNull(state.places[to].guard())
        assertEquals(state.lastEncounter, state.encounterAt(to))
    }

    @Test
    fun losingDrivesTheHeroBackWithHalfHp() {
        val start = initial(3L).withHero("a") { it.copy(attack = 0, defense = 0, hp = 1) }
        val to = start.movesFor("a").first()
        val state = move(start, "a", to)
        assertEquals(false, assertNotNull(state.lastEncounter).won)
        assertEquals(RpgWorld.homes[0], state.positions["a"])
        assertNotNull(state.places[to].guard())
        val hero = state.heroes.getValue("a")
        assertEquals(hero.maxHp / 2, hero.hp)
        assertEquals(0, hero.xp)
    }

    @Test
    fun walkingToASafePlaceRestsWithoutAFight() {
        val base = initial(3L)
        val from = base.movesFor("a").first()
        val start = base.withHero("a") { it.copy(hp = 1) }.copy(positions = base.positions + ("a" to from))
        val state = move(start, "a", RpgWorld.homes[0])
        assertEquals(RpgWorld.homes[0], state.positions["a"])
        assertEquals(RpgContent.HERO_MAX_HP, state.heroes.getValue("a").hp)
        assertNull(state.lastEncounter)
        assertEquals(1, state.pickIndex)
    }

    @Test
    fun takingTheCastleStartsTheFinalBattleAtOnce() {
        val base = initial(3L)
        val gate = RpgWorld.neighbours(base.roads, RpgWorld.CASTLE).first()
        val start = base.withHero("a", ::champion).copy(positions = base.positions + ("a" to gate))
        val state = move(start, "a", RpgWorld.CASTLE)
        assertEquals("complete", state.phase)
        assertEquals(1, state.pickIndex)
        val final = assertNotNull(state.finalBattle)
        assertEquals("a", final.castleHolder)
        assertEquals("a", state.winner)
        assertEquals(state.heroes.getValue("a").maxHp, final.startHp["a"], "taking the castle heals")
    }

    @Test
    fun onlyTheCastleGuardianKeepsItsWounds() {
        val base = initial(3L)
        // Hits hard enough to hurt anything here, but falls to the first blow.
        fun glassCannon(hero: Hero) = hero.copy(attack = 12, defense = 0, agility = 99, hp = 1)
        val gate = RpgWorld.neighbours(base.roads, RpgWorld.CASTLE).first()
        val start = base.withHero("a", ::glassCannon).copy(positions = base.positions + ("a" to gate))
        val guardian = assertNotNull(base.places[RpgWorld.CASTLE].guard())
        assertEquals(RpgContent.monstersById.getValue(guardian.id).maxHp + RpgContent.GUARDIAN_HP, guardian.maxHp)

        val once = move(start, "a", RpgWorld.CASTLE)
        val fight = assertNotNull(once.lastEncounter)
        assertEquals(false, fight.won)
        assertEquals(0, fight.monsterWounds)
        val wounds = once.places[RpgWorld.CASTLE].wounds
        assertEquals(fight.turns.filter { it.actor == "a" }.sumOf { it.damage }, wounds)
        assertTrue(wounds > 0)

        // The rival now meets a wounded guardian.
        val rival = once.withHero("b", ::glassCannon).copy(positions = once.positions + ("b" to gate))
        val twice = move(rival, "b", RpgWorld.CASTLE)
        assertEquals(wounds, assertNotNull(twice.lastEncounter).monsterWounds)
        assertTrue(twice.places[RpgWorld.CASTLE].wounds > wounds)

        val lair = base.places.first { it.id !in RpgWorld.homes && it.tier == 3 }.id
        val beside = base.withHero("a", ::glassCannon)
            .copy(positions = base.positions + ("a" to RpgWorld.neighbours(base.roads, lair).first()))
        val after = move(beside, "a", lair)
        assertEquals(false, assertNotNull(after.lastEncounter).won)
        assertEquals(0, after.places[lair].wounds)
    }

    @Test
    fun gamesFromBeforeTheWorldMapStillLoadButTakeNoTurns() {
        val hero = RpgJson.json.encodeToString(Progression.newHero())
        val old = """{"phase":"hunt","pickIndex":0,"draftOrder":["a","b"],"squares":[{"id":0,"tier":1,"monsterId":"ooze","claimedBy":null}],
            "heroes":{"a":$hero,"b":$hero},"lastEncounter":null,"finalBattle":null,"winner":null,"winReason":null}"""
        assertTrue(decode(old).places.isEmpty())
        assertEquals(listOf("placeOutOfRange"), errors(decode(old), """{"placeId":0}""", "a"))
    }
}
