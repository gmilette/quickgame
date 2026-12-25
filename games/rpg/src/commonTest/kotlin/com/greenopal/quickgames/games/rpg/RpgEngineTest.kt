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

    private companion object {
        /** The first player's village. */
        const val HOME = 0
    }

    private val players = listOf(PlayerRef("a", "A", 0), PlayerRef("b", "B", 1))
    private val config = RpgDefinition.configJson("large")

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
            assertTrue(turns <= state.draftOrder.size, "game ran past ${state.draftOrder.size} turns")
        }
        return decode(stateJson) to trace
    }

    @Test
    fun everyMapIsTheSameJourneyFromBothEnds() {
        for (map in RpgMaps.all) {
            assertEquals(map.size.monsters + 2, map.sites.size, map.id)
            assertEquals(map.sites.size, map.sites.map { it.name }.toSet().size, "${map.id} uses a name twice")
            val layouts = mutableSetOf<Set<Road>>()
            for (seed in 1L..100L) {
                val game = "${map.id} seed $seed"
                val places = map.generatePlaces(SeededRng(seed))
                assertEquals(map.castle, places.single { it.isCastle }.id)
                assertTrue(map.homes.all { places[it].guard() == null })
                assertEquals(map.size.monsters, places.count { it.guard() != null }, game)
                for (place in places) assertEquals(place.tier, places[map.mirror(place.id)].tier)

                val roads = map.generateRoads(SeededRng(seed))
                val pairs = roads.map { setOf(it.a, it.b) }.toSet()
                assertEquals(roads.size, pairs.size, "$game has a road twice")
                assertEquals(pairs, pairs.map { road -> road.map { map.mirror(it) }.toSet() }.toSet())
                assertTrue(places.all { roads.neighbours(it.id).size >= 2 }, "$game has a dead end")
                val distances = map.homes.map { roads.distancesFrom(it) }
                assertTrue(distances.all { it.size == places.size }, "$game has places cut off")
                val shortest = if (map.size == MapSize.LARGE) 5 else 4
                assertTrue(
                    distances.all { it.getValue(map.castle) in shortest..map.size.longestWayToCastle },
                    "$game: the castle is ${distances[0].getValue(map.castle)} roads away"
                )
                layouts += roads.toSet()
            }
            assertTrue(layouts.size > 10, "${map.id}: only ${layouts.size} road layouts in 100 games")
        }
    }

    @Test
    fun eachSizePicksBetweenItsOwnMaps() {
        assertEquals(RpgMaps.all.size, RpgMaps.byId.size)
        for (size in MapSize.entries) {
            val config = RpgDefinition.configJson(size.id)
            val games = (1L..60L).map { decode(RpgDefinition.initialStateJson(config, players, it)) }
            assertEquals(RpgMaps.ofSize(size).map { it.id }.toSet(), games.map { it.mapId }.toSet())
            assertTrue(games.all { it.draftOrder.size == size.turns && it.places.size == it.map?.sites?.size })
        }
        assertTrue(RpgDefinition.defaultVariant in RpgDefinition.configVariants)
        // Games from before there were sizes are still listed by name.
        assertEquals("standard", RpgDefinition.variantName("standard"))
    }

    @Test
    fun gamesDifferInWhichMonstersTurnUp() {
        val casts = (1L..40L).map { seed -> initial(seed).places.mapNotNull { it.monsterId }.toSet() }
        assertTrue(casts.toSet().size > 35, "only ${casts.toSet().size} different casts in 40 games")
        assertEquals(RpgContent.monstersById.keys, casts.flatten().toSet())
        for (seed in 1L..40L) {
            val byTier = initial(seed).places.filter { it.tier > 0 && !it.isCastle }.groupBy { it.tier }
            for ((tier, places) in byTier) {
                val counts = places.groupingBy { it.monsterId }.eachCount().values
                assertTrue(counts.size <= RpgContent.KINDS_PER_TIER)
                assertTrue(counts.max() - counts.min() <= 1, "seed $seed tier $tier is uneven: $counts")
            }
        }
    }

    @Test
    fun aStingIgnoresArmourAndSpikesHurtTheAttacker() {
        fun damageTaken(quirk: String): Int {
            val monster = RpgContent.monsters.first { it.tier == 2 }.copy(quirk = quirk, quirkAmount = 3, agility = 0)
            val hero = Combatant.ofHero("a", Progression.newHero().copy(defense = 16, attack = 0, hp = 500, maxHp = 500))
            val fight = Combat.fight(hero, Combatant.ofMonster(monster), SeededRng(4L), finalBattle = false)
            if (quirk == "thorns") assertTrue(fight.turns.filter { it.actor == "a" && it.damage > 0 }.all { it.thorns == 3 })
            return fight.turns.filter { it.actor != "a" }.sumOf { it.damage }
        }
        assertTrue(damageTaken("pierce") > damageTaken("thorns"))
    }

    @Test
    fun heroesStartAtOppositeVillagesAndTakeTurnsInSnakeOrder() {
        val state = initial(1L)
        assertEquals(mapOf("a" to 0, "b" to state.places.lastIndex), state.positions)
        assertEquals(listOf("a", "b", "b", "a", "a", "b", "b", "a"), state.draftOrder.take(8))
        assertEquals(MapSize.LARGE.turns / 2, state.turnsLeft("a"))
    }

    @Test
    fun randomGamesAlwaysFinishWithAWinner() {
        for (seed in 1L..200L) {
            val (state, _) = playRandomGame(seed)
            assertEquals("complete", state.phase)
            assertNotNull(state.winner)
            val final = assertNotNull(state.finalBattle)
            assertTrue(state.pickIndex == state.draftOrder.size || final.castleHolder != null)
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
        assertEquals(listOf("noRoadThere"), errors(state, """{"placeId":${state.castle.id}}""", "a"))
        assertEquals(listOf("noRoadThere"), errors(state, """{"placeId":${state.positions["a"]}}""", "a"))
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
        assertEquals(HOME, state.positions["a"])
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
        val state = move(start, "a", HOME)
        assertEquals(HOME, state.positions["a"])
        assertEquals(RpgContent.HERO_MAX_HP, state.heroes.getValue("a").hp)
        assertNull(state.lastEncounter)
        assertEquals(1, state.pickIndex)
    }

    @Test
    fun takingTheCastleStartsTheFinalBattleAtOnce() {
        val base = initial(3L)
        val gate = base.roads.neighbours(base.castle.id).first()
        val start = base.withHero("a", ::champion).copy(positions = base.positions + ("a" to gate))
        val state = move(start, "a", base.castle.id)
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
        val gate = base.roads.neighbours(base.castle.id).first()
        val start = base.withHero("a", ::glassCannon).copy(positions = base.positions + ("a" to gate))
        val guardian = assertNotNull(base.castle.guard())
        assertEquals(RpgContent.monstersById.getValue(guardian.id).maxHp + MapSize.LARGE.guardianHp, guardian.maxHp)

        val once = move(start, "a", base.castle.id)
        val fight = assertNotNull(once.lastEncounter)
        assertEquals(false, fight.won)
        assertEquals(0, fight.monsterWounds)
        val wounds = once.castle.wounds
        assertEquals(fight.turns.filter { it.actor == "a" }.sumOf { it.damage }, wounds)
        assertTrue(wounds > 0)

        // The rival now meets a wounded guardian.
        val rival = once.withHero("b", ::glassCannon).copy(positions = once.positions + ("b" to gate))
        val twice = move(rival, "b", base.castle.id)
        assertEquals(wounds, assertNotNull(twice.lastEncounter).monsterWounds)
        assertTrue(twice.castle.wounds > wounds)

        val lair = base.places.first { it.tier == 3 }.id
        val beside = base.withHero("a", ::glassCannon)
            .copy(positions = base.positions + ("a" to base.roads.neighbours(lair).first()))
        val after = move(beside, "a", lair)
        assertEquals(false, assertNotNull(after.lastEncounter).won)
        assertEquals(0, after.places[lair].wounds)
    }

    @Test
    fun gamesFromBeforeThereWereSizesTakeNoTurns() {
        val now = initial(3L)
        val old = now.copy(mapId = "", places = now.places.map { it.copy(isCastle = false) })
        assertNull(old.map)
        assertEquals(listOf("olderMap"), errors(old, """{"placeId":${old.movesFor("a").first()}}""", "a"))
    }

    @Test
    fun gamesFromBeforeTheWorldMapStillLoadButTakeNoTurns() {
        val hero = RpgJson.json.encodeToString(Progression.newHero())
        val old = """{"phase":"hunt","pickIndex":0,"draftOrder":["a","b"],"squares":[{"id":0,"tier":1,"monsterId":"ooze","claimedBy":null}],
            "heroes":{"a":$hero,"b":$hero},"lastEncounter":null,"finalBattle":null,"winner":null,"winReason":null}"""
        assertTrue(decode(old).places.isEmpty())
        assertEquals(listOf("olderMap"), errors(decode(old), """{"placeId":0}""", "a"))
    }
}
