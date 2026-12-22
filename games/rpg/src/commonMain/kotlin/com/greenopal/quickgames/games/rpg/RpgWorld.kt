package com.greenopal.quickgames.games.rpg

import com.greenopal.quickgames.core.engine.SeededRng
import kotlinx.serialization.Serializable

/** What the land looks like around a place. Only affects the picture. */
enum class Biome { TOWN, PLAINS, FOREST, HILLS, SWAMP, DESERT, MOUNTAINS, RUINS, CASTLE }

/** A fixed spot on the world map. [x] and [y] are in map pixels, 0 until [RpgWorld.SIZE]. */
data class Site(val name: String, val biome: Biome, val x: Int, val y: Int)

/** A road between two places, walkable both ways. */
@Serializable
data class Road(val a: Int, val b: Int) {
    fun other(place: Int): Int? = when (place) {
        a -> b
        b -> a
        else -> null
    }
}

/**
 * The world: an island with the castle in the centre and a home village at the south and north
 * ends. Place ids are laid out so that [mirror] is the same spot turned half way round the castle.
 * Every road and every tier is mirrored that way, so both heroes face an equal journey. The places
 * never change; each game rolls its own monsters and leaves out a few of the roads.
 */
object RpgWorld {
    const val SIZE = 400

    /** Rows from the southern village up to the walls: 1-3, 4-9, 10-15, then the gates and flanks 16-19. */
    private val southSites = listOf(
        Site("South Haven", Biome.TOWN, 200, 372),
        Site("Miller's Field", Biome.PLAINS, 120, 352),
        Site("Whisper Wood", Biome.FOREST, 200, 326),
        Site("Fox Hills", Biome.HILLS, 280, 352),
        Site("Murk Fen", Biome.SWAMP, 54, 324),
        Site("Thornwood", Biome.FOREST, 108, 302),
        Site("Shepherd's Rest", Biome.PLAINS, 162, 292),
        Site("Barrow Downs", Biome.PLAINS, 238, 292),
        Site("Red Canyon", Biome.DESERT, 292, 302),
        Site("Dune Sea", Biome.DESERT, 346, 324),
        Site("Drowned Village", Biome.SWAMP, 32, 268),
        Site("Witch's Hollow", Biome.FOREST, 84, 252),
        Site("Old Battlefield", Biome.RUINS, 140, 254),
        Site("Broken Tower", Biome.RUINS, 260, 254),
        Site("Bone Desert", Biome.DESERT, 316, 252),
        Site("Lost Oasis", Biome.DESERT, 368, 268),
        Site("South Gate", Biome.RUINS, 200, 250),
        Site("West Gate", Biome.RUINS, 142, 204),
        Site("Troll Pass", Biome.MOUNTAINS, 88, 202),
        Site("Wyrm Peaks", Biome.MOUNTAINS, 34, 204)
    )

    /** The northern places, each the twin of a southern one, from the walls out to the village. */
    private val northLooks = listOf(
        "Giant's Teeth" to Biome.MOUNTAINS,
        "Eagle's Nest" to Biome.MOUNTAINS,
        "East Gate" to Biome.RUINS,
        "North Gate" to Biome.RUINS,
        "Frost Moor" to Biome.HILLS,
        "Goblin Camp" to Biome.HILLS,
        "Sunken Temple" to Biome.RUINS,
        "Standing Stones" to Biome.RUINS,
        "Spider Nest" to Biome.FOREST,
        "Salt Marsh" to Biome.SWAMP,
        "Stony Rise" to Biome.HILLS,
        "Raven Wood" to Biome.FOREST,
        "Old Orchard" to Biome.PLAINS,
        "Crow's Field" to Biome.PLAINS,
        "Shadow Grove" to Biome.FOREST,
        "Reed Marsh" to Biome.SWAMP,
        "Elder Grove" to Biome.FOREST,
        "Windy Meadow" to Biome.PLAINS,
        "Bramble Hill" to Biome.HILLS,
        "North Watch" to Biome.TOWN
    )

    val sites: List<Site> = southSites +
        Site("The Castle", Biome.CASTLE, SIZE / 2, SIZE / 2) +
        northLooks.mapIndexed { i, (name, biome) ->
            val twin = southSites[southSites.size - 1 - i]
            Site(name, biome, SIZE - twin.x, SIZE - twin.y)
        }

    val CASTLE = southSites.size
    val homes = listOf(0, sites.size - 1)

    fun mirror(id: Int): Int = sites.size - 1 - id

    /** Roads in every game. Each stands for itself and its mirror image. */
    private val mainRoads = listOf(
        Road(0, 1), Road(0, 2), Road(0, 3), Road(1, 4), Road(3, 9), Road(4, 10), Road(9, 15),
        Road(10, 19), Road(19, 25), Road(16, 20), Road(17, 20)
    )

    /** Roads that some games leave out. */
    private val sideRoads = listOf(
        Road(1, 5), Road(2, 6), Road(2, 7), Road(3, 8), Road(4, 5), Road(5, 6), Road(6, 7), Road(7, 8),
        Road(8, 9), Road(5, 11), Road(5, 12), Road(6, 12), Road(7, 13), Road(8, 13), Road(8, 14),
        Road(10, 11), Road(11, 12), Road(13, 14), Road(14, 15), Road(11, 18), Road(12, 16), Road(13, 16),
        Road(12, 17), Road(17, 18), Road(18, 19), Road(18, 26), Road(17, 27)
    )

    private const val ROADS_LEFT_OUT = 6
    private const val LONGEST_WAY_TO_CASTLE = 6

    private fun Road.withMirror() = listOf(this, Road(mirror(a), mirror(b)))

    fun generateRoads(rng: SeededRng): List<Road> {
        var kept = sideRoads
        var leftOut = 0
        for (road in rng.shuffle(sideRoads)) {
            if (leftOut == ROADS_LEFT_OUT) break
            val roads = allRoads(kept - road)
            if (isGoodMap(roads)) {
                kept = kept - road
                leftOut += 1
            }
        }
        return allRoads(kept)
    }

    private fun allRoads(side: List<Road>): List<Road> = (mainRoads + side).flatMap { it.withMirror() }

    /** No dead ends, everything reachable, and the castle not too far from home. */
    private fun isGoodMap(roads: List<Road>): Boolean {
        if (sites.indices.any { neighbours(roads, it).size < 2 }) return false
        val fromHome = distances(roads, homes[0])
        return fromHome.size == sites.size && fromHome.getValue(CASTLE) <= LONGEST_WAY_TO_CASTLE
    }

    fun neighbours(roads: List<Road>, place: Int): List<Int> = roads.mapNotNull { it.other(place) }

    /** How many roads away each reachable place is from [start]. */
    fun distances(roads: List<Road>, start: Int): Map<Int, Int> {
        val found = mutableMapOf(start to 0)
        val queue = ArrayDeque(listOf(start))
        while (queue.isNotEmpty()) {
            val here = queue.removeFirst()
            for (next in neighbours(roads, here)) {
                if (next in found) continue
                found[next] = found.getValue(here) + 1
                queue += next
            }
        }
        return found
    }

    /**
     * Monsters get tougher towards the castle: tier 1 around the villages, then a row of tiers 1
     * and 2, then a row of tiers 2 and 3. Of the castle's gates one opposite pair is tier 3 and
     * the other is a tier 4 lair, and so are the flanks beyond them. The guardian is tier 4.
     */
    fun generatePlaces(rng: SeededRng): List<Place> {
        val tiers = IntArray(sites.size)
        fun setPair(id: Int, tier: Int) {
            tiers[id] = tier
            tiers[mirror(id)] = tier
        }
        fun setRow(first: Int, vararg row: Int) =
            rng.shuffle(row.toList()).forEachIndexed { i, tier -> setPair(first + i, tier) }
        setRow(1, 1, 1, 1)
        setRow(4, 1, 1, 2, 2, 2, 2)
        setRow(10, 2, 2, 2, 3, 3, 3)
        setRow(16, 3, 4)
        setRow(18, 3, 4)
        tiers[CASTLE] = RpgContent.CASTLE_TIER
        return tiers.mapIndexed { id, tier ->
            val roster = when (id) {
                in homes -> emptyList()
                CASTLE -> RpgContent.castleGuardians
                else -> RpgContent.rosterByTier.getValue(tier).map { it.id }
            }
            val monster = if (roster.isEmpty()) null else roster[rng.nextInt(roster.size)]
            Place(id, tier, monster, clearedBy = null)
        }
    }
}
