package com.greenopal.quickgames.games.squad

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/** Every sprite and tile is drawn at this many game pixels square, then scaled up to the board's squares. */
internal const val TILE = 32

private val palette = mapOf(
    'k' to Color(0xFF0B0B14), 'v' to Color(0xFF6BC8F8), 'V' to Color(0xFFDDF5FF), 's' to Color(0xFFE0A878),
    'S' to Color(0xFFA86848), 'g' to Color(0xFFA4A4BC), 'G' to Color(0xFF4A4A62), 'y' to Color(0xFFF8D878),
    'Y' to Color(0xFFFFF2B8), 'p' to Color(0xFF8F5CF0), 'P' to Color(0xFFF2EAFF), 'h' to Color(0xFF5A3C2C),
    'H' to Color(0xFF2E1E16), 'd' to Color(0xFF141420)
)

/** Team colours for the sprite letters A (light), B (mid) and C (dark), plus the facing tick. */
private class Team(val a: Color, val b: Color, val c: Color, val tick: Color) {
    fun colour(letter: Char): Color? = when (letter) {
        'A' -> a
        'B' -> b
        'C' -> c
        else -> null
    }
}

private val you = Team(Color(0xFFC8F8BA), Color(0xFF7BE87B), Color(0xFF3E9450), Color(0xFF7BE87B))
private val rival = Team(Color(0xFFFFC4B0), Color(0xFFF87858), Color(0xFFA63E2C), Color(0xFFF87858))

private fun team(mine: Boolean) = if (mine) you else rival

// ---- Sprite construction: a 32x32 grid of palette letters, facing east, lit from the top left ----

private class SpriteGrid(val cells: CharArray = CharArray(TILE * TILE) { '.' }) {
    operator fun get(x: Int, y: Int): Char = cells[y * TILE + x]

    fun put(x: Int, y: Int, c: Char) {
        if (x >= 0 && y >= 0 && x < TILE && y < TILE) cells[y * TILE + x] = c
    }

    fun rect(x: Int, y: Int, w: Int, h: Int, c: Char) {
        for (j in 0 until h) for (i in 0 until w) put(x + i, y + j, c)
    }

    /** Rectangle with a light top row and left column, dark bottom row and right column. */
    fun shaded(x: Int, y: Int, w: Int, h: Int, light: Char, mid: Char, dark: Char) {
        rect(x, y, w, h, mid)
        rect(x, y, w, 1, light)
        rect(x, y, 1, h, light)
        rect(x, y + h - 1, w, 1, dark)
        rect(x + w - 1, y, 1, h, dark)
    }

    /** Filled ellipse shaded like a sphere. */
    fun sphere(cx: Double, cy: Double, rx: Double, ry: Double, light: Char, mid: Char, dark: Char) {
        for (y in floor(cy - ry).toInt()..ceil(cy + ry).toInt()) {
            for (x in floor(cx - rx).toInt()..ceil(cx + rx).toInt()) {
                val nx = (x - cx) / rx
                val ny = (y - cy) / ry
                if (nx * nx + ny * ny > 1) continue
                val d = nx * 0.6 + ny * 0.8
                put(x, y, if (d < -0.35) light else if (d > 0.45) dark else mid)
            }
        }
    }

    fun line(x0: Int, y0: Int, x1: Int, y1: Int, c: Char, w: Int = 1) {
        val dx = abs(x1 - x0)
        val dy = -abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx + dy
        var x = x0
        var y = y0
        while (true) {
            rect(x, y, w, w, c)
            if (x == x1 && y == y1) break
            val e2 = 2 * err
            if (e2 >= dy) {
                err += dy
                x += sx
            }
            if (e2 <= dx) {
                err += dx
                y += sy
            }
        }
    }

    /** A copy with a one-pixel dark outline around everything drawn. */
    fun outlined(): SpriteGrid {
        val out = SpriteGrid(cells.copyOf())
        for (y in 0 until TILE) for (x in 0 until TILE) {
            if (this[x, y] != '.') continue
            val edge = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) ->
                val nx = x + dx
                val ny = y + dy
                nx in 0 until TILE && ny in 0 until TILE && this[nx, ny] != '.'
            }
            if (edge) out.put(x, y, 'k')
        }
        return out
    }

    fun legs(wide: Boolean = false) {
        if (wide) {
            shaded(10, 22, 6, 7, 'B', 'C', 'C')
            shaded(17, 22, 6, 7, 'A', 'B', 'C')
            rect(17, 24, 6, 1, 'A')
            shaded(9, 28, 8, 3, 'g', 'G', 'G')
            shaded(17, 28, 8, 3, 'g', 'G', 'G')
            return
        }
        shaded(13, 22, 4, 7, 'B', 'C', 'C')
        shaded(17, 22, 4, 7, 'A', 'B', 'C')
        rect(17, 24, 4, 1, 'A')
        shaded(12, 28, 6, 3, 'g', 'G', 'G')
        shaded(17, 28, 7, 3, 'g', 'G', 'G')
    }

    fun torso(x: Int, w: Int, y: Int = 13, h: Int = 10) {
        shaded(x, y, w, h, 'A', 'B', 'C')
        rect(x + 2, y + 2, w - 5, 1, 'A')
        rect(x + 1, y + 4, w - 3, 1, 'C')
        rect(x, y + h - 2, w, 2, 'G')
        rect(x + (w shr 1) - 1, y + h - 2, 2, 2, 'y')
    }

    fun helmet() {
        sphere(16.0, 8.0, 6.0, 6.0, 'A', 'B', 'C')
        rect(18, 6, 5, 4, 'v')
        rect(19, 6, 3, 1, 'V')
        rect(18, 9, 5, 1, 'C')
        rect(15, 12, 4, 2, 's')
        rect(15, 13, 4, 1, 'S')
    }

    fun frontArm(x: Int = 18) = shaded(x, 14, 3, 6, 'A', 'B', 'C')

    fun hand(x: Int, y: Int) {
        rect(x, y, 2, 2, 's')
        put(x + 1, y + 1, 'S')
    }

    fun autoRifle() {
        rect(11, 18, 17, 2, 'g')
        rect(11, 19, 17, 1, 'G')
        rect(9, 18, 3, 3, 'G')
        rect(19, 20, 2, 3, 'G')
        rect(22, 17, 2, 1, 'G')
        rect(28, 18, 2, 1, 'G')
    }
}

private const val DOWN = "DOWN"

private val builders: Map<String, SpriteGrid.() -> Unit> = mapOf(
    "SERGEANT" to {
        sphere(12.0, 15.0, 3.0, 2.5, 'B', 'C', 'C')
        // Back arm down, hand resting on the belt.
        shaded(9, 15, 3, 6, 'B', 'C', 'C')
        hand(9, 20)
        legs()
        torso(11, 12)
        line(11, 13, 21, 20, 'y')
        // Front arm held straight out, one-handed pistol.
        shaded(18, 14, 7, 3, 'A', 'B', 'C')
        hand(24, 14)
        rect(25, 12, 6, 2, 'g')
        rect(25, 13, 6, 1, 'G')
        put(26, 12, 'V')
        rect(25, 14, 2, 3, 'G')
        put(28, 14, 'G')
        // Big front shoulder pad with two chevrons.
        sphere(19.0, 14.0, 4.5, 3.5, 'A', 'B', 'C')
        line(16, 13, 18, 15, 'y'); line(18, 15, 20, 13, 'y')
        line(18, 12, 20, 14, 'y'); line(20, 14, 22, 12, 'y')
        hand(20, 18)
        // Open-faced helmet with goggles pushed up.
        sphere(16.0, 7.0, 6.0, 5.5, 'A', 'B', 'C')
        sphere(18.5, 9.5, 3.5, 3.5, 's', 's', 'S')
        rect(15, 4, 8, 2, 'v')
        rect(16, 4, 3, 1, 'V')
        put(20, 9, 'k')
        rect(19, 12, 3, 1, 'S')
        rect(14, 11, 3, 3, 'C')
    },
    "TROOPER" to {
        sphere(12.0, 15.0, 3.0, 2.5, 'B', 'C', 'C')
        legs()
        torso(11, 12)
        autoRifle()
        frontArm()
        hand(20, 18)
        helmet()
        line(11, 5, 9, 1, 'G')
        put(9, 0, 'v')
    },
    "MARKSMAN" to {
        rect(8, 13, 6, 14, 'C')
        rect(7, 19, 2, 8, 'C')
        line(13, 14, 9, 26, 'B')
        legs()
        torso(11, 11)
        rect(6, 17, 25, 2, 'g')
        rect(6, 18, 25, 1, 'G')
        rect(5, 17, 4, 4, 'G')
        rect(15, 15, 8, 2, 'G')
        rect(23, 15, 1, 2, 'v')
        line(27, 19, 26, 23, 'G'); line(28, 19, 29, 23, 'G')
        frontArm()
        hand(20, 17)
        sphere(16.0, 8.0, 7.0, 7.0, 'B', 'C', 'C')
        line(11, 4, 7, 9, 'C', 2)
        sphere(19.0, 9.0, 4.0, 4.0, 'd', 'd', 'd')
        rect(19, 8, 3, 2, 'v')
        put(20, 8, 'V')
    },
    "HEAVY" to {
        shaded(4, 12, 5, 9, 'g', 'G', 'G')
        rect(5, 14, 3, 1, 'v'); rect(5, 17, 3, 1, 'v')
        legs(wide = true)
        torso(8, 17, 12, 11)
        sphere(10.0, 13.0, 4.0, 3.0, 'A', 'B', 'C')
        sphere(22.0, 13.0, 4.0, 3.0, 'A', 'B', 'C')
        sphere(16.0, 7.0, 6.5, 5.5, 'A', 'B', 'C')
        rect(17, 6, 6, 2, 'v')
        rect(18, 6, 3, 1, 'V')
        rect(18, 9, 4, 1, 'C'); rect(18, 11, 4, 1, 'C')
        shaded(10, 15, 18, 5, 'g', 'G', 'G')
        rect(12, 16, 10, 1, 'g')
        rect(23, 14, 1, 7, 'G'); rect(25, 14, 1, 7, 'G')
        rect(28, 15, 2, 5, 'v')
        rect(29, 16, 1, 3, 'V')
        hand(19, 19)
    },
    "STRIKER" to {
        line(13, 13, 4, 19, 'y', 2)
        shaded(12, 22, 4, 6, 'B', 'C', 'C')
        rect(10, 27, 5, 3, 'G')
        shaded(18, 22, 4, 7, 'A', 'B', 'C')
        shaded(18, 28, 7, 3, 'g', 'G', 'G')
        torso(12, 10)
        rect(12, 12, 9, 2, 'y')
        rect(13, 12, 5, 1, 'Y')
        line(21, 19, 30, 4, 'p', 3)
        line(22, 19, 31, 4, 'P', 1)
        rect(19, 18, 3, 3, 'G')
        frontArm(18)
        hand(20, 18)
        sphere(15.0, 7.0, 5.5, 5.0, 'h', 'h', 'H')
        line(11, 4, 7, 2, 'h', 2)
        line(11, 8, 7, 8, 'H', 2)
        sphere(18.0, 8.0, 3.5, 4.0, 's', 's', 'S')
        rect(17, 7, 5, 1, 'v')
        put(20, 7, 'V')
    },
    DOWN to {
        rect(5, 28, 18, 2, 'g'); rect(5, 29, 18, 1, 'G')
        shaded(2, 20, 8, 5, 'B', 'C', 'C')
        shaded(1, 19, 3, 7, 'g', 'G', 'G')
        shaded(9, 18, 11, 8, 'A', 'B', 'C')
        rect(9, 18, 2, 8, 'G')
        sphere(24.0, 22.0, 5.0, 5.0, 'A', 'B', 'C')
        rect(26, 20, 3, 4, 'v')
        put(27, 20, 'V')
    }
)

// ---- Terrain and overlays, drawn in game pixels ----

/** Xorshift32, bit-for-bit the same sequence as the design mock-up. */
private class Rng(seed: Int) {
    private var s = if (seed == 0) 1 else seed

    fun next(): Double {
        s = s xor (s shl 13)
        s = s xor (s ushr 17)
        s = s xor (s shl 5)
        return (s.toLong() and 0xFFFFFFFFL) / 4294967296.0
    }

    fun below(n: Int): Int = (next() * n).toInt()
}

private fun DrawScope.px(x: Int, y: Int, c: Color, w: Int = 1, h: Int = 1) =
    drawRect(c, Offset(x.toFloat(), y.toFloat()), Size(w.toFloat(), h.toFloat()))

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r, g, b).copy(alpha = a)

private fun DrawScope.rivet(x: Int, y: Int) {
    px(x, y, Color(0xFF46466A), 2, 2)
    px(x, y, Color(0xFF5A5A80))
    px(x + 1, y + 2, Color(0xFF16162A), 2, 1)
}

private val allRivets = listOf(
    3 to 3, 12 to 3, 20 to 3, 27 to 3, 3 to 12, 12 to 12, 20 to 12, 27 to 12,
    3 to 20, 12 to 20, 20 to 20, 27 to 20, 3 to 27, 12 to 27, 20 to 27, 27 to 27
)
private val edgeRivets = listOf(3 to 3, 27 to 3, 3 to 12, 27 to 12, 3 to 20, 27 to 20, 3 to 27, 27 to 27)
private val cornerRivets = listOf(3 to 3, 27 to 3, 3 to 27, 27 to 27)

private fun DrawScope.floorTile(seed: Int, zone: Boolean) {
    val r = Rng(seed * 7919 + 13)
    val t = TILE
    px(0, 0, Color(0xFF26263C), t, t)
    px(0, 0, Color(0xFF32324E), t, 1)
    px(0, 0, Color(0xFF2E2E48), 1, t)
    px(0, t - 1, Color(0xFF18182A), t, 1)
    px(t - 1, 0, Color(0xFF18182A), 1, t)
    val style = r.next()
    when {
        style < 0.45 -> {
            px(16, 1, Color(0xFF1C1C2F), 1, t - 2); px(17, 1, Color(0xFF2D2D47), 1, t - 2)
            px(1, 16, Color(0xFF1C1C2F), t - 2, 1); px(1, 17, Color(0xFF2D2D47), t - 2, 1)
            for ((x, y) in allRivets) if (r.next() < 0.6) rivet(x, y)
        }
        style < 0.75 -> {
            px(1, 16, Color(0xFF1C1C2F), t - 2, 1); px(1, 17, Color(0xFF2D2D47), t - 2, 1)
            for ((x, y) in edgeRivets) rivet(x, y)
        }
        else -> {
            px(6, 6, Color(0xFF20203A), 20, 20)
            for (i in 8 until 25 step 3) px(7, i, Color(0xFF16162A), 18, 1)
            px(6, 6, Color(0xFF34345A), 20, 1)
            for ((x, y) in cornerRivets) rivet(x, y)
        }
    }
    repeat(14) {
        val x = 2 + r.below(28)
        val y = 2 + r.below(28)
        px(x, y, if (r.next() < 0.5) Color(0xFF2D2D46) else Color(0xFF202034))
    }
    if (r.next() < 0.5) {
        val x = 4 + r.below(20)
        val y = 4 + r.below(20)
        for (i in 0 until 5) px(x + i, y + (i shr 1), Color(0xFF30304A))
    }
    if (zone) {
        px(0, 0, rgba(248, 216, 120, 0.07f), t, t)
        val c = Color(0xFFC2A85A)
        for ((x, y, fx, fy) in listOf(listOf(2, 2, 1, 1), listOf(t - 3, 2, -1, 1), listOf(2, t - 3, 1, -1), listOf(t - 3, t - 3, -1, -1))) {
            for (i in 0 until 7) {
                px(x + i * fx, y, c); px(x + i * fx, y + fy, c)
                px(x, y + i * fy, c); px(x + fx, y + i * fy, c)
            }
        }
    }
}

private fun DrawScope.wallTile(openBelow: Boolean) {
    val t = TILE
    val topH = if (openBelow) 20 else t
    px(0, 0, Color(0xFF7E7E98), t, topH)
    px(0, 0, Color(0xFFA8A8C0), t, 1)
    px(0, 1, Color(0xFF9494AE), t, 1)
    px(0, 0, Color(0xFF9292AC), 1, topH)
    px(t - 1, 0, Color(0xFF62627C), 1, topH)
    val panelTop = 4
    val panelBottom = topH - 5
    px(5, panelTop, Color(0xFF5E5E7A), 22, 1)
    px(5, panelTop + 1, Color(0xFF6E6E8A), 22, panelBottom - panelTop - 1)
    px(5, panelBottom, Color(0xFF9A9AB4), 22, 1)
    px(5, panelTop, Color(0xFF5E5E7A), 1, panelBottom - panelTop)
    var y = panelTop + 3
    while (y < panelBottom - 1) {
        px(9, y, Color(0xFF54546E), 14, 1)
        px(9, y + 1, Color(0xFF7A7A96), 14, 1)
        y += 3
    }
    for ((x, by) in listOf(2 to 2, t - 4 to 2, 2 to topH - 4, t - 4 to topH - 4)) {
        px(x, by, Color(0xFFB8B8CC), 2, 2)
        px(x + 1, by + 1, Color(0xFF5A5A72))
    }
    if (openBelow) {
        px(0, topH, Color(0xFF4E4E66), t, t - topH)
        px(0, topH, Color(0xFF62627C), t, 1)
        px(0, topH + 1, Color(0xFF3E3E54), t, 1)
        for (x in 0 until t) {
            for (sy in topH + 3..topH + 6) {
                px(x, sy, if ((x + sy) % 8 < 4) Color(0xFFB09A4C) else Color(0xFF30304A))
            }
        }
        px(0, topH + 7, Color(0xFF3A3A50), t, 1)
        for (x in listOf(4, t - 6)) {
            px(x, 28, Color(0xFF76768E), 2, 2)
            px(x + 1, 29, Color(0xFF3A3A50))
        }
        px(12, topH + 8, Color(0xFF44445A), 1, 3)
        px(21, topH + 8, Color(0xFF44445A), 1, 2)
        px(0, t - 1, Color(0xFF26263A), t, 1)
    }
}

private fun DrawScope.rubbleTile(seed: Int) {
    floorTile(seed, zone = false)
    val r = Rng(seed * 104729 + 7)
    repeat(10) {
        val concrete = r.next() < 0.35
        val w = 3 + r.below(4)
        val h = 2 + r.below(3)
        val x = 1 + r.below(TILE - 2 - w)
        val y = 2 + r.below(TILE - 4 - h)
        val base = if (concrete) Color(0xFF5E5E72) else Color(0xFF5C4A36)
        val lit = if (concrete) Color(0xFF8A8AA0) else Color(0xFF866C4E)
        val shade = if (concrete) Color(0xFF3A3A4C) else Color(0xFF3E3024)
        px(x, y + h, Color(0xFF14100C), w, 1)
        px(x, y, base, w, h)
        px(x, y, lit, w - 1, 1)
        px(x, y, lit, 1, h - 1)
        px(x + w - 1, y + 1, shade, 1, h - 1)
    }
    repeat(16) {
        px(1 + r.below(30), 1 + r.below(30), if (r.next() < 0.5) Color(0xFF6E5A40) else Color(0xFF46382A))
    }
}

private fun DrawScope.coreTile(seed: Int, f: Boolean, destroyed: Boolean) {
    floorTile(seed, zone = false)
    if (!destroyed) {
        val glow = rgba(179, 136, 255, if (f) 0.3f else 0.16f)
        px(7, 1, glow, 18, 24)
        px(9, 3, glow, 14, 20)
    } else {
        px(4, 10, rgba(6, 6, 12, 0.55f), 24, 20)
        px(7, 8, rgba(6, 6, 12, 0.4f), 18, 2)
    }
    px(5, 22, Color(0xFF3A3A54), 22, 5)
    px(5, 22, Color(0xFF56567A), 22, 1)
    px(5, 22, Color(0xFF4A4A66), 1, 5)
    px(26, 22, Color(0xFF2A2A3E), 1, 5)
    px(6, 27, Color(0xFF15151F), 20, 2)
    for (x in listOf(8, 15, 22)) px(x, 24, if (f && !destroyed) Color(0xFFB388FF) else Color(0xFF5A4A82), 2, 1)
    if (!destroyed) {
        px(10, 3, Color(0xFF6A5A9A), 12, 2)
        px(12, 5, Color(0xFF9A70F0), 8, 17)
        px(12, 5, Color(0xFFB388FF), 6, 17)
        px(14, 6, if (f) Color(0xFFFFFFFF) else Color(0xFFE6DCFF), 3, 15)
        for (y in listOf(8, 13, 18)) px(11, y, Color(0xFF6A5A9A), 10, 1)
        px(10, 21, Color(0xFF6A5A9A), 12, 1)
        px(if (f) 23 else 8, if (f) 6 else 12, Color(0xFFF2EAFF))
        px(if (f) 7 else 24, if (f) 15 else 4, Color(0xFFD8C8FF))
    } else {
        val stub = Color(0xFF4A3A6A)
        val crack = Color(0xFF15151F)
        px(12, 15, stub, 8, 7)
        px(12, 13, stub, 2, 2); px(16, 12, stub, 2, 3); px(19, 14, stub, 1, 1)
        px(13, 15, Color(0xFF5E4C86), 1, 6)
        px(15, 17, crack, 1, 2); px(16, 19, crack, 2, 1); px(18, 16, crack, 1, 2)
        px(10, 22, crack, 3, 1)
        px(if (f) 21 else 10, if (f) 11 else 14, Color(0xFFF8D878))
        px(if (f) 22 else 9, if (f) 10 else 13, Color(0xFFFFF2B8))
    }
}

private fun DrawScope.fogTile() {
    px(0, 0, rgba(6, 6, 14, 0.5f), TILE, TILE)
    val dither = rgba(6, 6, 14, 0.55f)
    for (y in 0 until TILE) for (x in (y % 2) until TILE step 2) px(x, y, dither)
}

private val ghostEdge = rgba(200, 200, 230, 0.7f)
private val ghostFill = rgba(150, 150, 180, 0.35f)

private fun DrawScope.sprite(g: SpriteGrid, team: Team?, flip: Boolean, ghost: Boolean) {
    for (y in 0 until TILE) for (x in 0 until TILE) {
        val c = g[x, y]
        if (c == '.') continue
        val dx = if (flip) TILE - 1 - x else x
        if (ghost) {
            if ((dx + y) % 2 != 0) continue
            px(dx, y, if (c == 'k') ghostEdge else ghostFill)
        } else {
            px(dx, y, team?.colour(c) ?: palette[c] ?: Color.Magenta)
        }
    }
}

/**
 * The board's pixel art. Each sprite and tile is drawn once into a 32x32 [ImageBitmap] and cached,
 * then scaled up with [drawTile] so the pixels stay crisp.
 */
internal object SquadSprites {
    private val grids = HashMap<String, SpriteGrid>()
    private val cache = HashMap<String, ImageBitmap>()

    private fun grid(kind: String): SpriteGrid = grids.getOrPut(kind) {
        val build = builders[kind] ?: builders.getValue("TROOPER")
        SpriteGrid().apply(build).outlined()
    }

    private fun cached(key: String, draw: DrawScope.() -> Unit): ImageBitmap = cache.getOrPut(key) {
        val image = ImageBitmap(TILE, TILE)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(TILE.toFloat(), TILE.toFloat())) { draw() }
        image
    }

    /** A living unit; sprites face east and are mirrored when the unit faces anywhere westward. */
    fun unit(kind: String, mine: Boolean, facing: Int): ImageBitmap {
        val flip = Dir.dx[facing] < 0
        return cached("unit:$kind:$mine:$flip") { sprite(grid(kind), team(mine), flip, ghost = false) }
    }

    fun down(mine: Boolean): ImageBitmap = cached("down:$mine") { sprite(grid(DOWN), team(mine), flip = false, ghost = false) }

    /** The dithered outline left where an enemy was last seen. */
    fun ghost(kind: String): ImageBitmap = cached("ghost:$kind") { sprite(grid(kind), null, flip = true, ghost = true) }

    fun fog(): ImageBitmap = cached("fog") { fogTile() }

    /**
     * The terrain tile for one square. Floor detail is seeded by the square's position; a wall shows its
     * striped front face only over open ground; [pulse] picks the core's animation frame.
     */
    fun terrain(grid: Grid, x: Int, y: Int, zone: Boolean, pulse: Boolean): ImageBitmap {
        val seed = y * 31 + x + 1
        val terrain = grid.terrain(x, y)
        return when {
            terrain == SquadContent.WALL -> {
                val openBelow = grid.terrain(x, y + 1) != SquadContent.WALL
                cached("wall:$openBelow") { wallTile(openBelow) }
            }
            grid.rows[y][x] == SquadContent.CORE -> {
                val destroyed = terrain != SquadContent.CORE
                cached("core:$seed:$pulse:$destroyed") { coreTile(seed, pulse, destroyed) }
            }
            terrain == SquadContent.RUBBLE -> cached("rubble:$seed") { rubbleTile(seed) }
            else -> cached("floor:$seed:$zone") { floorTile(seed, zone) }
        }
    }
}

internal fun tileBounds(x: Int, y: Int, side: Float): Pair<IntOffset, IntSize> {
    val left = (x * side).roundToInt()
    val top = (y * side).roundToInt()
    return IntOffset(left, top) to IntSize(((x + 1) * side).roundToInt() - left, ((y + 1) * side).roundToInt() - top)
}

/** Draws a cached 32x32 [image] over board square ([x], [y]) without smoothing. */
internal fun DrawScope.drawTile(image: ImageBitmap, x: Int, y: Int, side: Float) {
    val (offset, size) = tileBounds(x, y, side)
    drawImage(image, IntOffset.Zero, IntSize(TILE, TILE), offset, size, filterQuality = FilterQuality.None)
}

/** Runs [block] with the coordinates of board square ([x], [y]) set to its 32x32 game pixels. */
internal inline fun DrawScope.inTile(x: Int, y: Int, side: Float, block: DrawScope.() -> Unit) {
    val (offset, size) = tileBounds(x, y, side)
    translate(offset.x.toFloat(), offset.y.toFloat()) {
        scale(size.width / TILE.toFloat(), size.height / TILE.toFloat(), Offset.Zero) { block() }
    }
}

// ---- Unit markers, called inside [inTile] ----

/** Corner brackets: yellow around the selected unit. */
internal fun DrawScope.brackets(c: Color) {
    val n = 8
    val t = TILE
    for ((x, y, fx, fy) in listOf(listOf(0, 0, 1, 1), listOf(t - 1, 0, -1, 1), listOf(0, t - 1, 1, -1), listOf(t - 1, t - 1, -1, -1))) {
        for (i in 0 until n) {
            px(x + i * fx, y, c); px(x + i * fx, y + fy, c)
            px(x, y + i * fy, c); px(x + fx, y + i * fy, c)
        }
    }
}

internal val selectionColour = Color(0xFFF8D878)

/** A bar on the edge (or corner) of the tile the unit is facing, in its team colour. */
internal fun DrawScope.facingTick(dir: Int, mine: Boolean) {
    val c = team(mine).tick
    val t = TILE
    val dx = Dir.dx[dir]
    val dy = Dir.dy[dir]
    if (dx == 0) {
        px(10, if (dy < 0) 0 else t - 2, c, 12, 2)
        return
    }
    if (dy == 0) {
        px(if (dx > 0) t - 2 else 0, 10, c, 2, 12)
        return
    }
    px(if (dx > 0) t - 8 else 0, if (dy > 0) t - 2 else 0, c, 8, 2)
    px(if (dx > 0) t - 2 else 0, if (dy > 0) t - 8 else 0, c, 2, 8)
}

/** Shown only once a unit has taken damage: green, then yellow, then red. */
internal fun DrawScope.healthBar(hp: Int, maxHp: Int) {
    if (hp >= maxHp) return
    px(6, 3, Color(0xFF0B0B14), 20, 4)
    val r = hp.toDouble() / maxHp
    val w = max(1, (18 * r).roundToInt())
    val c = when {
        r > 0.6 -> Color(0xFF7BE87B)
        r > 0.3 -> Color(0xFFF8D878)
        else -> Color(0xFFF87858)
    }
    px(7, 4, c, w, 2)
    px(7, 4, Color.White.copy(alpha = 0.35f), w, 1)
}
