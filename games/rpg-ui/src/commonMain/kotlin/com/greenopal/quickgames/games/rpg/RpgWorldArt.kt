package com.greenopal.quickgames.games.rpg

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.greenopal.quickgames.core.ui.PixelGrid
import com.greenopal.quickgames.core.ui.toImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Draws a map: an island in the sea, each part coloured and planted by the [Biome] of the nearest
 * place, with a river on each side running from the castle's moat to the coast. The land is the same
 * in every game on that map; only the roads differ, and they turn into bridges where they cross
 * water. Kept muted so the monsters and heroes drawn on top stand out.
 */
internal class RpgWorldArt private constructor(private val map: RpgMap) {

    private val side = map.size.side
    private val castle = map.sites[map.castle]

    /** Gives each map its own coastline and textures. */
    private val salt = RpgMaps.all.indexOf(map) * 10
    private val siteX = DoubleArray(map.sites.size) { map.sites[it].x.toDouble() }
    private val siteY = DoubleArray(map.sites.size) { map.sites[it].y.toDouble() }

    /** How far out to sea: below 1 is land, 1 is the shoreline. */
    private fun shore(x: Int, y: Int): Double {
        val dx = abs(x - side / 2) / (side / 2 - 5.0)
        val dy = abs(y - side / 2) / (side / 2 - 5.0)
        val edge = sqrt(sqrt(dx * dx * dx * dx + dy * dy * dy * dy))
        // Too far inland for the noise to matter. This runs for every pixel, so it has to be quick.
        if (edge < 0.85) return edge
        return edge + 0.05 * noise(x.toDouble(), y.toDouble(), 22.0, salt + 1) +
            0.025 * noise(x.toDouble(), y.toDouble(), 8.0, salt + 2)
    }

    /** The biome of the nearest place, with wavy borders. This runs for every pixel, so it has to be quick. */
    private fun biomeAt(x: Int, y: Int): Biome {
        val wx = x + 9 * noise(x.toDouble(), y.toDouble(), 16.0, salt + 3)
        val wy = y + 9 * noise(x.toDouble(), y.toDouble(), 16.0, salt + 4)
        var nearest = 0
        var least = Double.MAX_VALUE
        for (i in siteX.indices) {
            val dx = siteX[i] - wx
            val dy = siteY[i] - wy
            val squared = dx * dx + dy * dy
            if (squared < least) {
                least = squared
                nearest = i
            }
        }
        return map.sites[nearest].biome
    }

    /** The pixels along [road]: a gentle bend, always the same for the same two places. */
    fun roadPoints(road: Road): List<Pair<Int, Int>> {
        val a = map.sites[road.a]
        val b = map.sites[road.b]
        val length = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
        val straight = road.a == map.castle || road.b == map.castle
        val bend = if (straight) 0.0 else (if (hash(road.a, road.b, 5) < 0.5) -1 else 1) * length * 0.12
        val mx = (a.x + b.x) / 2 - (b.y - a.y) / length * bend
        val my = (a.y + b.y) / 2 + (b.x - a.x) / length * bend
        val steps = (length * 1.5).toInt()
        return (0..steps).map { i ->
            val t = i.toDouble() / steps
            val u = 1 - t
            val x = u * u * a.x + 2 * u * t * mx + t * t * b.x
            val y = u * u * a.y + 2 * u * t * my + t * t * b.y
            x.roundToInt() to y.roundToInt()
        }
    }

    /** The pixels of the road between two places, in walking order. */
    fun roadPoints(from: Int, to: Int, roads: List<Road>): List<Pair<Int, Int>> {
        val road = roads.first { it.other(from) == to }
        return roadPoints(road).let { if (road.a == from) it else it.reversed() }
    }

    fun grid(roads: List<Road>): PixelGrid = PixelGrid(side).apply {
        val water = BooleanArray(side * side)
        paintLand(water)
        paintWaters(water)
        val nearRoad = BooleanArray(side * side)
        val paths = roads.map { roadPoints(it) }
        for ((x, y) in paths.flatten()) markAround(nearRoad, x, y, 5)
        plant(water, nearRoad)
        paintRoads(paths, water)
        for (site in map.sites) if (site.biome != Biome.CASTLE) clearing(site)
        for (id in map.homes) village(map.sites[id])
        drawCastle(castle.x, castle.y)
    }

    private fun markAround(mask: BooleanArray, x: Int, y: Int, reach: Int) {
        for (j in -reach..reach) for (i in -reach..reach) {
            if (x + i in 0 until side && y + j in 0 until side) mask[(y + j) * side + x + i] = true
        }
    }

    private fun PixelGrid.paintLand(water: BooleanArray) {
        for (y in 0 until side) for (x in 0 until side) {
            val shore = shore(x, y)
            if (shore >= 1.0) {
                water[y * side + x] = true
                val wave = noise(x.toDouble(), y * 2.5, 9.0, 6)
                put(
                    x, y,
                    when {
                        shore < 1.012 -> '3'
                        shore < 1.05 -> '2'
                        shore < 1.09 || wave > 0.6 -> '1'
                        else -> '0'
                    }
                )
            } else if (shore > 0.965) {
                put(x, y, if (shore > 0.985) 's' else 'S')
            } else {
                val (light, dark) = ground(biomeAt(x, y))
                put(x, y, if (noise(x.toDouble(), y.toDouble(), 7.0, salt + 7) > 0.25) dark else light)
            }
        }
    }

    /** The moat, the rivers and the lakes, light along the far bank and deep along the near one. */
    private fun PixelGrid.paintWaters(water: BooleanArray) {
        val fresh = BooleanArray(side * side)
        fun wet(x: Int, y: Int) {
            if (x in 0 until side && y in 0 until side && !water[y * side + x]) fresh[y * side + x] = true
        }
        for (y in castle.y - 32..castle.y + 32) for (x in castle.x - 32..castle.x + 32) {
            if (hypot((x - castle.x).toDouble(), (y - castle.y).toDouble()) in MOAT_INNER..MOAT_OUTER) wet(x, y)
        }
        for ((from, to) in map.river.zipWithNext()) {
            val steps = hypot((to.first - from.first).toDouble(), (to.second - from.second).toDouble()).toInt() * 2
            for (i in 0..steps) {
                val straightX = from.first + (to.first - from.first) * i / steps
                val straightY = from.second + (to.second - from.second) * i / steps
                val x = straightX + (2 * noise(straightY.toDouble(), 5.0, 9.0, 9)).roundToInt()
                val y = straightY + (2 * noise(straightX.toDouble(), 0.0, 9.0, 8)).roundToInt()
                for (v in -2..2) for (u in -2..2) {
                    if (abs(u) + abs(v) == 4) continue
                    wet(x + u, y + v)
                    wet(side - x - u, side - y - v)
                }
            }
        }
        for (lake in map.lakes) for (v in -lake.height..lake.height) for (u in -lake.width..lake.width) {
            val nx = u.toDouble() / lake.width
            val ny = v.toDouble() / lake.height
            if (nx * nx + ny * ny + 0.25 * noise(lake.x + u.toDouble(), lake.y + v.toDouble(), 8.0, 9) > 0.9) continue
            wet(lake.x + u, lake.y + v)
            wet(side - lake.x - u, side - lake.y - v)
        }
        fun dry(x: Int, y: Int) = x in 0 until side && y in 0 until side && !fresh[y * side + x] && !water[y * side + x]
        for (y in 0 until side) for (x in 0 until side) {
            if (fresh[y * side + x]) put(x, y, if (dry(x, y - 1)) '3' else if (dry(x, y + 1) || dry(x, y + 2)) '1' else '2')
        }
        for (i in fresh.indices) if (fresh[i]) water[i] = true
    }

    /** Trees, hills, peaks and so on, back to front, keeping clear of water, roads and places. */
    private fun PixelGrid.plant(water: BooleanArray, nearRoad: BooleanArray) {
        val rng = Random(2024 + salt)
        for (row in 0 until side / 6) for (column in 0 until side / 7) {
            val x = column * 7 + rng.nextInt(5) + if (row % 2 == 0) 0 else 3
            val y = row * 6 + rng.nextInt(4)
            val roll = rng.nextInt(100)
            if (x !in 6 until side - 6 || y !in 10 until side - 4 || shore(x, y) > 0.95) continue
            if (nearRoad[y * side + x]) continue
            if ((-9..1).any { j -> (-5..5).any { i -> water[(y + j) * side + x + i] } }) continue
            if (map.sites.any { hypot((it.x - x).toDouble(), (it.y - y + 3).toDouble()) < CLEARING }) continue
            when (biomeAt(x, y)) {
                Biome.FOREST -> if (roll < 88) pine(x, y)
                Biome.PLAINS, Biome.TOWN -> when {
                    roll < 14 -> bush(x, y)
                    roll < 34 -> put(x, y, if (roll % 2 == 0) 'y' else 'e')
                    roll < 60 -> tuft(x, y, 'l')
                }
                Biome.HILLS -> if (roll < 42) hill(x, y) else if (roll < 60) tuft(x, y, 'l')
                Biome.SWAMP -> if (roll < 32) pond(x, y) else if (roll < 65) tuft(x, y, 'c')
                Biome.DESERT -> if (roll < 18) cactus(x, y) else if (roll < 55) dune(x, y)
                Biome.MOUNTAINS -> if (roll < 72) peak(x, y, 5 + roll % 4)
                Biome.SNOW -> when {
                    roll < 34 -> snowyPine(x, y)
                    roll < 42 -> peak(x, y, 4 + roll % 3)
                    roll < 70 -> drift(x, y)
                }
                Biome.RUINS, Biome.CASTLE -> if (roll < 16) pillar(x, y) else if (roll < 40) tuft(x, y, 'l')
            }
        }
    }

    private fun PixelGrid.paintRoads(paths: List<List<Pair<Int, Int>>>, water: BooleanArray) {
        fun wet(x: Int, y: Int) = x in 0 until side && y in 0 until side && water[y * side + x]
        for (path in paths) for ((x, y) in path) rect(x - 2, y - 2, 5, 5, if (wet(x, y)) 'B' else 'P')
        for (path in paths) path.forEachIndexed { i, (x, y) ->
            rect(x - 1, y - 1, 3, 3, if (!wet(x, y)) 'p' else if (i / 2 % 2 == 0) 'b' else 'B')
        }
    }

    companion object {
        private const val MOAT_INNER = 25.0
        private const val MOAT_OUTER = 30.0
        private const val CLEARING = 19.0
        private val byMap = HashMap<String, RpgWorldArt>()

        /** Call from the main thread. */
        fun of(map: RpgMap): RpgWorldArt = byMap.getOrPut(map.id) { RpgWorldArt(map) }

        val palette: Map<Char, Long> = mapOf(
            // Sea, shallows, foam and beach.
            '0' to 0xFF1B3A66, '1' to 0xFF27538A, '2' to 0xFF3B74AC, '3' to 0xFF7FB2D0,
            's' to 0xFFC8AE74, 'S' to 0xFFA88E58,
            // Ground: plains, forest floor, hills, swamp, desert, mountains, ruins, snow.
            'g' to 0xFF41692F, 'G' to 0xFF385C2A, 'f' to 0xFF2C4F2A, 'F' to 0xFF254424,
            'h' to 0xFF5A7038, 'H' to 0xFF4C6030, 'm' to 0xFF44502F, 'M' to 0xFF384428,
            'd' to 0xFFB8954F, 'D' to 0xFFA48244, 'r' to 0xFF635D54, 'R' to 0xFF544F48,
            'v' to 0xFF5E6444, 'V' to 0xFF51573C, '4' to 0xFFA2B0C6, '5' to 0xFF90A0BA,
            // Things that grow and stand there.
            't' to 0xFF6FA050, 'T' to 0xFF3F7038, 'Y' to 0xFF27492A, 'u' to 0xFF4A3020,
            'l' to 0xFF5C8A42, 'y' to 0xFFE8CC70, 'e' to 0xFFD88AAE, 'c' to 0xFF4F8048,
            'a' to 0xFFA39A8C, 'A' to 0xFF7A7268, 'q' to 0xFF4A443E, 'n' to 0xFFE6EAF0,
            // Roads, bridges and clearings.
            'p' to 0xFFC49E64, 'P' to 0xFF7E6238, 'b' to 0xFFA87848, 'B' to 0xFF5E4024,
            // Buildings.
            'w' to 0xFFD8D4CC, 'W' to 0xFFA6A29C, 'x' to 0xFF6E6A6C, 'o' to 0xFFC05840, 'O' to 0xFF84382C,
            'z' to 0xFFF8D878, 'i' to 0xFF5A6CB0, 'I' to 0xFF3A4678, 'k' to 0xFF14121C
        )
    }
}

private fun hash(x: Int, y: Int, salt: Int): Double {
    var h = x * 374761393 + y * 668265263 + salt * 1274126177
    h = (h xor (h ushr 13)) * 1103515245
    h = h xor (h ushr 16)
    return (h and 0x7FFFFFFF) / 2147483647.0
}

/** Smooth noise from -1 to 1 with features about [scale] pixels wide. */
private fun noise(x: Double, y: Double, scale: Double, salt: Int): Double {
    val gx = floor(x / scale)
    val gy = floor(y / scale)
    fun ease(t: Double) = t * t * (3 - 2 * t)
    val fx = ease(x / scale - gx)
    val fy = ease(y / scale - gy)
    val ix = gx.toInt()
    val iy = gy.toInt()
    val top = hash(ix, iy, salt) * (1 - fx) + hash(ix + 1, iy, salt) * fx
    val bottom = hash(ix, iy + 1, salt) * (1 - fx) + hash(ix + 1, iy + 1, salt) * fx
    return (top * (1 - fy) + bottom * fy) * 2 - 1
}

private fun ground(biome: Biome): Pair<Char, Char> = when (biome) {
    Biome.PLAINS, Biome.TOWN -> 'g' to 'G'
    Biome.FOREST -> 'f' to 'F'
    Biome.HILLS -> 'h' to 'H'
    Biome.SWAMP -> 'm' to 'M'
    Biome.DESERT -> 'd' to 'D'
    Biome.MOUNTAINS -> 'r' to 'R'
    Biome.SNOW -> '4' to '5'
    Biome.RUINS, Biome.CASTLE -> 'v' to 'V'
}

/** The things that stand on the land, each drawn with its foot at a given pixel. */
private fun PixelGrid.snowyPine(x: Int, y: Int) {
    pine(x, y)
    for (row in 0..4 step 2) for (i in -(row + 1) / 2..0) put(x + i, y - 8 + row, 'n')
}

private fun PixelGrid.drift(x: Int, y: Int) {
    rect(x - 2, y - 1, 4, 1, 'n')
    rect(x - 3, y, 7, 1, 'n')
}

private fun PixelGrid.pine(x: Int, y: Int) {
    rect(x, y - 1, 1, 2, 'u')
    for (row in 0..6) {
        val half = (row + 1) / 2
        for (i in -half..half) put(x + i, y - 8 + row, if (i < 0) 't' else if (i == half && half > 0) 'Y' else 'T')
    }
}

private fun PixelGrid.bush(x: Int, y: Int) {
    put(x, y, 'u')
    sphere(x.toDouble(), y - 3.0, 3.0, 2.6, 't', 'T', 'Y')
}

private fun PixelGrid.tuft(x: Int, y: Int, c: Char) {
    put(x - 1, y - 1, c)
    put(x, y, c)
    put(x + 1, y - 1, c)
}

private fun PixelGrid.hill(x: Int, y: Int) {
    for (row in 0..3) {
        val half = listOf(2, 4, 5, 5)[row]
        for (i in -half..half) put(x + i, y - 3 + row, if (i < -half / 2) 't' else if (i > half / 2) 'Y' else 'l')
    }
}

private fun PixelGrid.pond(x: Int, y: Int) {
    ellipse(x.toDouble(), y.toDouble(), 4.0, 1.8, '1')
    rect(x - 2, y - 1, 3, 1, '2')
    rect(x + 3, y - 4, 1, 4, 'c')
    put(x + 3, y - 5, 'u')
}

private fun PixelGrid.dune(x: Int, y: Int) {
    rect(x - 3, y, 3, 1, 's')
    rect(x, y - 1, 3, 1, 's')
    rect(x - 1, y + 1, 5, 1, 'S')
}

private fun PixelGrid.cactus(x: Int, y: Int) {
    rect(x, y - 6, 2, 7, 'c')
    rect(x + 1, y - 6, 1, 7, 'Y')
    rect(x - 2, y - 4, 1, 2, 'c')
    put(x - 1, y - 3, 'c')
    rect(x + 3, y - 5, 1, 2, 'c')
    put(x + 2, y - 4, 'c')
}

private fun PixelGrid.peak(x: Int, y: Int, height: Int) {
    for (row in 0..height) for (i in -row..row) {
        val c = when {
            row <= height / 3 -> if (i <= 0) 'n' else 'a'
            i < 0 -> 'a'
            i == row -> 'q'
            else -> 'A'
        }
        put(x + i, y - height + row, c)
    }
}

private fun PixelGrid.pillar(x: Int, y: Int) {
    rect(x, y - 4, 2, 5, 'a')
    rect(x + 1, y - 4, 1, 5, 'A')
    rect(x - 1, y, 4, 1, 'A')
}

/** Trodden ground under each place, for its monster to stand on. */
private fun PixelGrid.clearing(site: Site) {
    ellipse(site.x.toDouble(), site.y + 7.0, 13.0, 6.0, 'P')
    ellipse(site.x.toDouble(), site.y + 6.5, 11.5, 4.8, 'p')
}

private fun PixelGrid.village(site: Site) {
    fun house(x: Int, y: Int, roof: Char, shade: Char) {
        rect(x, y, 9, 6, 'w')
        rect(x + 7, y, 2, 6, 'W')
        rect(x + 3, y + 2, 2, 4, 'u')
        put(x + 6, y + 2, 'z')
        for (row in 0..3) rect(x - 1 + row, y - 1 - row, 11 - 2 * row, 1, if (row == 0) shade else roof)
    }
    house(site.x - 17, site.y - 5, 'o', 'O')
    house(site.x + 9, site.y - 5, 'i', 'I')
}

/** The castle on its island in the moat: a keep between two pairs of towers, flags flying. */
private fun PixelGrid.drawCastle(cx: Int, cy: Int) {
    fun tower(x: Int, y: Int, w: Int, h: Int) {
        shaded(x, y, w, h, 'w', 'W', 'x')
        for (i in 0 until w step 3) rect(x + i, y - 2, 2, 2, 'w')
        rect(x + w / 2, y + 5, 1, 3, 'k')
    }
    fun roof(x: Int, y: Int, w: Int) {
        for (row in 0..w / 2) rect(x + row, y - row, w - 2 * row, 1, if (row == 0) 'I' else 'i')
        val top = y - w / 2
        rect(x + w / 2, top - 5, 1, 5, 'x')
        rect(x + w / 2 + 1, top - 5, 4, 2, 'o')
    }
    // Keep and its roof behind, then the curtain wall with the gate, then the corner towers.
    tower(cx - 7, cy - 14, 14, 22)
    roof(cx - 8, cy - 15, 16)
    shaded(cx - 16, cy - 2, 32, 15, 'w', 'W', 'x')
    for (i in 0 until 32 step 4) rect(cx - 16 + i, cy - 4, 2, 2, 'w')
    tower(cx - 20, cy - 8, 8, 23)
    tower(cx + 12, cy - 8, 8, 23)
    roof(cx - 21, cy - 9, 10)
    roof(cx + 11, cy - 9, 10)
    rect(cx - 4, cy + 4, 8, 10, 'B')
    rect(cx - 3, cy + 3, 6, 1, 'B')
    for (i in -3..2 step 2) rect(cx + i, cy + 5, 1, 9, 'k')
    rect(cx - 9, cy + 3, 2, 3, 'z')
    rect(cx + 7, cy + 3, 2, 3, 'z')
}

/** Crossed swords marking a cleared place, whose fight can be watched again. */
internal object BattleIcon {
    val palette: Map<Char, Long> = mapOf(
        's' to 0xFFE8ECF4, 'S' to 0xFF9AA0B4, 'g' to 0xFFF8D878, 'h' to 0xFF8A5A34, 'k' to 0xFF0B0B14
    )

    fun grid(): PixelGrid = PixelGrid(12).apply {
        line(1, 1, 7, 7, 's')
        line(2, 1, 7, 6, 'S')
        line(10, 1, 4, 7, 's')
        line(9, 1, 4, 6, 'S')
        line(6, 9, 9, 6, 'g')
        line(2, 6, 5, 9, 'g')
        line(8, 8, 10, 10, 'h')
        line(3, 8, 1, 10, 'h')
    }.outlined()

    val image: ImageBitmap by lazy { grid().toImageBitmap { c -> palette[c]?.let { Color(it) } } }
}

/** The world as an image. Keeps the last few, for going back and forth between games. */
internal object WorldImages {
    private const val KEEP = 3
    private val cache = LinkedHashMap<Pair<String, List<Road>>, ImageBitmap>()

    fun cached(map: RpgMap, roads: List<Road>): ImageBitmap? = cache[map.id to roads]

    /** Draws the world away from the main thread, as it is big enough to notice. Call from the main thread. */
    suspend fun load(map: RpgMap, roads: List<Road>): ImageBitmap {
        cached(map, roads)?.let { return it }
        val art = RpgWorldArt.of(map)
        val image = withContext(Dispatchers.Default) {
            art.grid(roads).toImageBitmap { c -> RpgWorldArt.palette[c]?.let { Color(it) } }
        }
        if (cache.size >= KEEP) cache.remove(cache.keys.first())
        cache[map.id to roads] = image
        return image
    }
}
