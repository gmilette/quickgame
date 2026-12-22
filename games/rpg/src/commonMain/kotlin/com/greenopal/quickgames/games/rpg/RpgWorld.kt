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
    const val SIZE = 240

    private val southSites = listOf(
        Site("South Haven", Biome.TOWN, 120, 220),
        Site("Miller's Field", Biome.PLAINS, 62, 204),
        Site("Whisper Wood", Biome.FOREST, 120, 188),
        Site("Fox Hills", Biome.HILLS, 178, 204),
        Site("Murk Fen", Biome.SWAMP, 24, 172),
        Site("Thornwood", Biome.FOREST, 82, 164),
        Site("Barrow Downs", Biome.PLAINS, 158, 164),
        Site("Dune Sea", Biome.DESERT, 216, 172),
        Site("South Gate", Biome.RUINS, 120, 157),
        Site("West Gate", Biome.RUINS, 70, 126),
        Site("Wyrm Peaks", Biome.MOUNTAINS, 24, 126)
    )
    private val northLooks = listOf(
        "Giant's Teeth" to Biome.MOUNTAINS,
        "East Gate" to Biome.RUINS,
        "North Gate" to Biome.RUINS,
        "Frost Moor" to Biome.HILLS,
        "Raven Wood" to Biome.FOREST,
        "Old Orchard" to Biome.PLAINS,
        "Salt Marsh" to Biome.SWAMP,
        "Stony Rise" to Biome.HILLS,
        "Elder Grove" to Biome.FOREST,
        "Windy Meadow" to Biome.PLAINS,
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
        Road(0, 1), Road(0, 2), Road(0, 3), Road(1, 4), Road(3, 7), Road(4, 10), Road(10, 15),
        Road(8, 11), Road(9, 11)
    )

    /** Roads that some games leave out. */
    private val sideRoads = listOf(
        Road(1, 5), Road(2, 5), Road(2, 6), Road(3, 6), Road(4, 9), Road(5, 8), Road(6, 8),
        Road(5, 9), Road(9, 10), Road(9, 15), Road(9, 16)
    )

    private const val ROADS_LEFT_OUT = 3
    private const val LONGEST_WAY_TO_CASTLE = 5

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
     * Monsters get tougher towards the castle: tier 1 around the villages, mostly tier 2 further
     * out, tier 3 near the walls. One of the three pairs near the walls is a tier 4 lair, so one
     * approach to the castle may be much harder than the others. The castle's guardian is tier 4.
     */
    fun generatePlaces(rng: SeededRng): List<Place> {
        val tiers = IntArray(sites.size)
        fun setPair(id: Int, tier: Int) {
            tiers[id] = tier
            tiers[mirror(id)] = tier
        }
        for (id in 1..3) setPair(id, 1)
        rng.shuffle(listOf(1, 2, 2, 2)).forEachIndexed { i, tier -> setPair(4 + i, tier) }
        rng.shuffle(listOf(3, 3, 4)).forEachIndexed { i, tier -> setPair(8 + i, tier) }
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
