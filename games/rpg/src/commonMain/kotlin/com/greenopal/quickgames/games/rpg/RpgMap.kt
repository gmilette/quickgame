package com.greenopal.quickgames.games.rpg

import com.greenopal.quickgames.core.engine.SeededRng
import kotlinx.serialization.Serializable

/** What the land looks like around a place. Only affects the picture. */
enum class Biome { TOWN, PLAINS, FOREST, HILLS, SWAMP, DESERT, MOUNTAINS, SNOW, RUINS, CASTLE }

/** A fixed spot on a map. [x] and [y] are in map pixels, 0 until [MapSize.side]. */
data class Site(val name: String, val biome: Biome, val x: Int, val y: Int)

/** A lake on a map, an oval around ([x], [y]). Only affects the picture. */
data class Lake(val x: Int, val y: Int, val width: Int, val height: Int)

/** A road between two places, walkable both ways. */
@Serializable
data class Road(val a: Int, val b: Int) {
    fun other(place: Int): Int? = when (place) {
        a -> b
        b -> a
        else -> null
    }
}

fun List<Road>.neighbours(place: Int): List<Int> = mapNotNull { it.other(place) }

/** How many roads away each reachable place is from [start]. */
fun List<Road>.distancesFrom(start: Int): Map<Int, Int> {
    val found = mutableMapOf(start to 0)
    val queue = ArrayDeque(listOf(start))
    while (queue.isNotEmpty()) {
        val here = queue.removeFirst()
        for (next in neighbours(here)) {
            if (next in found) continue
            found[next] = found.getValue(here) + 1
            queue += next
        }
    }
    return found
}

/**
 * How big a game is, chosen when it is set up. All the maps of one size have the same number of
 * places and the same tiers, and play for the same number of turns.
 */
enum class MapSize(
    /** The game variant that picks this size. */
    val id: String,
    val label: String,
    /** The map's width and height in map pixels. */
    val side: Int,
    /** Turns before the final battle starts by itself, for both heroes together. */
    val turns: Int,
    /**
     * What the castle's guardian has over the same monster in a lair. A first attack often fails,
     * but its wounds last, so attacking early risks softening it up for the rival. Bigger maps
     * need more, as heroes reach the castle stronger.
     */
    val guardianHp: Int,
    val guardianAttack: Int,
    /** Tiers for the places on one side, row by row from the village to the castle's gates. */
    val tierRows: List<List<Int>>,
    /** The most roads a game leaves out, each together with its mirror image. */
    val roadsLeftOut: Int,
    val longestWayToCastle: Int
) {
    SMALL(
        "small", "Small", 240, 24, 12, 0,
        listOf(listOf(1, 1, 1), listOf(1, 2, 2, 2), listOf(3, 3, 4)), 3, 5
    ),
    MEDIUM(
        "medium", "Medium", 320, 30, 26, 2,
        listOf(listOf(1, 1, 1), listOf(1, 1, 2, 2, 2), listOf(2, 2, 3, 3), listOf(3, 4)), 4, 5
    ),
    LARGE(
        "large", "Large", 400, 32, 40, 4,
        listOf(listOf(1, 1, 1), listOf(1, 1, 2, 2, 2, 2), listOf(2, 2, 2, 3, 3, 3), listOf(3, 4), listOf(3, 4)), 6, 6
    );

    /** How many monsters a map this size has, with the castle's guardian. */
    val monsters: Int get() = tierRows.sumOf { it.size } * 2 + 1

    companion object {
        fun byId(id: String): MapSize? = entries.firstOrNull { it.id == id }
    }
}

/**
 * One map: an island with the castle in the centre and a home village at each end. Place ids are
 * laid out so that [mirror] is the same spot turned half way round the castle. Every road and
 * every tier is mirrored that way, so both heroes face an equal journey. The places never change;
 * each game rolls its own monsters and leaves out a few of the roads.
 *
 * [south] is the first hero's half, from their village to the castle's gates, in the order of
 * [MapSize.tierRows]. [north] names the twins of those places, from the gates out to the other
 * village. Each of [roads] ("0-1 0-2 ...") stands for itself and its mirror image.
 */
class RpgMap(
    val id: String,
    val name: String,
    val size: MapSize,
    south: List<Site>,
    north: List<Pair<String, Biome>>,
    roads: String,
    /** The river's course from the castle's moat to the sea. It has a mirror image too. */
    val river: List<Pair<Int, Int>>,
    val lakes: List<Lake> = emptyList()
) {
    val sites: List<Site> = south +
        Site("The Castle", Biome.CASTLE, size.side / 2, size.side / 2) +
        north.mapIndexed { i, (name, biome) ->
            val twin = south[south.size - 1 - i]
            Site(name, biome, size.side - twin.x, size.side - twin.y)
        }

    val castle: Int = south.size
    val homes: List<Int> = listOf(0, sites.size - 1)

    private val allRoads: List<Road> = roads.split(" ").map { road ->
        val (a, b) = road.split("-").map { it.toInt() }
        Road(a, b)
    }

    fun mirror(id: Int): Int = sites.size - 1 - id

    /** A game's roads: all of them but a few, never one from a village or into the castle. */
    fun generateRoads(rng: SeededRng): List<Road> {
        val fixed = homes + castle
        var kept = allRoads
        var leftOut = 0
        for (road in rng.shuffle(allRoads.filter { it.a !in fixed && it.b !in fixed })) {
            if (leftOut == size.roadsLeftOut) break
            if (isGoodMap(withMirrors(kept - road))) {
                kept = kept - road
                leftOut += 1
            }
        }
        return withMirrors(kept)
    }

    private fun withMirrors(roads: List<Road>): List<Road> =
        roads.flatMap { listOf(it, Road(mirror(it.a), mirror(it.b))) }

    /** No dead ends, everything reachable, and the castle not too far from home. */
    private fun isGoodMap(roads: List<Road>): Boolean {
        if (sites.indices.any { roads.neighbours(it).size < 2 }) return false
        val fromHome = roads.distancesFrom(homes[0])
        return fromHome.size == sites.size && fromHome.getValue(castle) <= size.longestWayToCastle
    }

    /**
     * A game's monsters. They get tougher towards the castle, following [MapSize.tierRows] with
     * the tiers shuffled within each row. Only some of the kinds in each tier turn up in any one
     * game, so that games differ, and those are dealt out evenly.
     */
    fun generatePlaces(rng: SeededRng): List<Place> {
        val tiers = IntArray(sites.size)
        var id = 1
        for (row in size.tierRows) for (tier in rng.shuffle(row)) {
            tiers[id] = tier
            tiers[mirror(id)] = tier
            id += 1
        }
        val cast = RpgContent.rosterByTier.mapValues { (_, roster) ->
            rng.shuffle(roster.map { it.id }).take(RpgContent.KINDS_PER_TIER)
        }
        val decks = cast.mapValues { mutableListOf<String>() }
        fun deal(tier: Int): String {
            val deck = decks.getValue(tier)
            if (deck.isEmpty()) deck += rng.shuffle(cast.getValue(tier))
            return deck.removeAt(deck.lastIndex)
        }
        val guardian = RpgContent.castleGuardians[rng.nextInt(RpgContent.castleGuardians.size)]
        // Dealt in a random order, or one side would always get the first cards.
        val monsters = arrayOfNulls<String>(sites.size)
        for (place in rng.shuffle(sites.indices.filter { tiers[it] > 0 })) monsters[place] = deal(tiers[place])
        return sites.indices.map { place ->
            if (place == castle) {
                Place(
                    place, RpgContent.CASTLE_TIER, guardian, clearedBy = null, isCastle = true,
                    extraHp = size.guardianHp, extraAttack = size.guardianAttack
                )
            } else {
                Place(place, tiers[place], monsters[place], clearedBy = null)
            }
        }
    }
}
