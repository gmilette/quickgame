package com.greenopal.quickgames.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A square of pixel art held as palette letters ('.' is transparent), built with a few drawing
 * primitives. Light comes from the top left. Turn it into an [ImageBitmap] with [toImageBitmap]
 * and draw it with [PixelImage] so the pixels stay crisp.
 */
class PixelGrid(val size: Int, val cells: CharArray = CharArray(size * size) { EMPTY }) {

    operator fun get(x: Int, y: Int): Char = cells[y * size + x]

    fun put(x: Int, y: Int, c: Char) {
        if (x in 0 until size && y in 0 until size) cells[y * size + x] = c
    }

    fun rect(x: Int, y: Int, w: Int, h: Int, c: Char) {
        for (j in 0 until h) for (i in 0 until w) put(x + i, y + j, c)
    }

    /** Rectangle with a light top row and left column, and a dark bottom row and right column. */
    fun shaded(x: Int, y: Int, w: Int, h: Int, light: Char, mid: Char, dark: Char) {
        rect(x, y, w, h, mid)
        rect(x, y, w, 1, light)
        rect(x, y, 1, h, light)
        rect(x, y + h - 1, w, 1, dark)
        rect(x + w - 1, y, 1, h, dark)
    }

    /** Filled ellipse in one colour. */
    fun ellipse(cx: Double, cy: Double, rx: Double, ry: Double, c: Char) = sphere(cx, cy, rx, ry, c, c, c)

    /** Filled ellipse shaded like a ball lit from the top left. */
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

    /** Fills the polygon through [points], given as x0, y0, x1, y1, ... */
    fun polygon(c: Char, vararg points: Int) {
        val n = points.size / 2
        var top = size
        var bottom = 0
        for (i in 0 until n) {
            top = min(top, points[2 * i + 1])
            bottom = max(bottom, points[2 * i + 1])
        }
        for (y in top..bottom) {
            val py = y + 0.5
            val xs = mutableListOf<Double>()
            for (i in 0 until n) {
                val ax = points[2 * i].toDouble()
                val ay = points[2 * i + 1].toDouble()
                val bx = points[2 * ((i + 1) % n)].toDouble()
                val by = points[2 * ((i + 1) % n) + 1].toDouble()
                if ((ay <= py && by > py) || (by <= py && ay > py)) xs += ax + (py - ay) / (by - ay) * (bx - ax)
            }
            xs.sort()
            for (k in 0 until xs.size - 1 step 2) {
                for (x in xs[k].roundToInt() until xs[k + 1].roundToInt()) put(x, y, c)
            }
        }
        for (i in 0 until n) {
            line(points[2 * i], points[2 * i + 1], points[2 * ((i + 1) % n)], points[2 * ((i + 1) % n) + 1], c)
        }
    }

    /** Copies the left half onto the right half, mirrored, for creatures that face the viewer. */
    fun mirror() {
        for (y in 0 until size) for (x in 0 until size / 2) {
            val c = this[x, y]
            if (c != EMPTY) put(size - 1 - x, y, c)
        }
    }

    /** A left-right mirror image, to turn a sprite around. */
    fun flipped(): PixelGrid {
        val out = PixelGrid(size)
        for (y in 0 until size) for (x in 0 until size) out.put(size - 1 - x, y, this[x, y])
        return out
    }

    /** A copy with a one-pixel [outline] around everything drawn. */
    fun outlined(outline: Char = OUTLINE): PixelGrid {
        val out = PixelGrid(size, cells.copyOf())
        for (y in 0 until size) for (x in 0 until size) {
            if (this[x, y] != EMPTY) continue
            val edge = (x > 0 && this[x - 1, y] != EMPTY) || (x < size - 1 && this[x + 1, y] != EMPTY) ||
                (y > 0 && this[x, y - 1] != EMPTY) || (y < size - 1 && this[x, y + 1] != EMPTY)
            if (edge) out.put(x, y, outline)
        }
        return out
    }

    /** The letters used, other than transparency. */
    fun letters(): Set<Char> = cells.filter { it != EMPTY }.toSet()

    companion object {
        const val EMPTY = '.'
        const val OUTLINE = 'k'
    }
}

/** Draws the grid into a [PixelGrid.size]-pixel square image. Letters [colour] has no colour for stay clear. */
fun PixelGrid.toImageBitmap(colour: (Char) -> Color?): ImageBitmap {
    val side = size
    val image = ImageBitmap(side, side)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(side.toFloat(), side.toFloat())) {
        for (y in 0 until side) {
            var x = 0
            while (x < side) {
                // Runs of one letter are drawn together, which matters for pictures as big as a map.
                val c = this@toImageBitmap[x, y]
                val start = x
                while (x < side && this@toImageBitmap[x, y] == c) x++
                if (c == PixelGrid.EMPTY) continue
                val color = colour(c) ?: continue
                drawRect(color, Offset(start.toFloat(), y.toFloat()), Size((x - start).toFloat(), 1f))
            }
        }
    }
    return image
}

/** Draws pixel art scaled to fill [modifier]'s square without smoothing. */
@Composable
fun PixelImage(image: ImageBitmap, modifier: Modifier, alpha: Float = 1f) {
    Canvas(modifier) {
        val side = min(size.width, size.height).roundToInt()
        val left = ((size.width - side) / 2).roundToInt()
        val top = ((size.height - side) / 2).roundToInt()
        drawImage(
            image,
            IntOffset.Zero,
            IntSize(image.width, image.height),
            IntOffset(left, top),
            IntSize(side, side),
            alpha = alpha,
            filterQuality = FilterQuality.None
        )
    }
}
