package com.greenopal.quickgames.games.rpg

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.greenopal.quickgames.core.ui.PixelGrid
import com.greenopal.quickgames.core.ui.toImageBitmap
import kotlin.random.Random

/**
 * Grassy plains under the hunt map. Every square is the same base green so neighbours join up
 * without seams; blades, tufts, flowers and stones vary per square from its [seed]. Kept dark and
 * muted so the monsters, which are lighter and outlined, stand out on top.
 */
internal object RpgTerrainArt {

    val palette: Map<Char, Long> = mapOf(
        'g' to 0xFF2F512C, 'G' to 0xFF264424, 'l' to 0xFF3D6234, 'L' to 0xFF4E7A42,
        'd' to 0xFF6E5A3A, 'D' to 0xFF54442C, 'r' to 0xFF9A9A92, 'R' to 0xFF62625C,
        'w' to 0xFFF4F0E0, 'y' to 0xFFF8D878, 'p' to 0xFFE890C0
    )

    fun grid(seed: Int): PixelGrid = PixelGrid(ART_SIZE).apply {
        val rng = Random(seed * 7919 + 17)
        rect(0, 0, ART_SIZE, ART_SIZE, 'g')
        // Darker and lighter patches so the green isn't flat.
        repeat(3) {
            val cx = rng.nextInt(ART_SIZE).toDouble()
            val cy = rng.nextInt(ART_SIZE).toDouble()
            ellipse(cx, cy, 3.0 + rng.nextInt(4), 2.0 + rng.nextInt(3), if (rng.nextBoolean()) 'G' else 'l')
        }
        // Grass blades: a dark stem with a light tip.
        repeat(18) {
            val x = rng.nextInt(ART_SIZE)
            val y = 1 + rng.nextInt(ART_SIZE - 1)
            put(x, y, 'G')
            put(x, y - 1, if (rng.nextInt(3) == 0) 'L' else 'G')
        }
        // Tufts: three blades fanning out.
        repeat(2 + rng.nextInt(3)) {
            val x = 1 + rng.nextInt(ART_SIZE - 2)
            val y = 2 + rng.nextInt(ART_SIZE - 2)
            put(x, y, 'l')
            put(x, y - 1, 'L')
            put(x - 1, y - 1, 'l')
            put(x + 1, y - 1, 'l')
            put(x - 1, y - 2, 'L')
            put(x + 1, y - 2, 'L')
        }
        when (rng.nextInt(5)) {
            0, 1 -> repeat(3 + rng.nextInt(4)) {
                val x = rng.nextInt(ART_SIZE)
                val y = rng.nextInt(ART_SIZE)
                put(x, y, listOf('w', 'y', 'p')[rng.nextInt(3)])
            }
            2 -> repeat(1 + rng.nextInt(2)) {
                val x = 1 + rng.nextInt(ART_SIZE - 3)
                val y = 1 + rng.nextInt(ART_SIZE - 3)
                rect(x, y, 2, 2, 'r')
                put(x + 1, y + 1, 'R')
                put(x, y + 2, 'G')
                put(x + 1, y + 2, 'G')
            }
            3 -> {
                val cx = 6.0 + rng.nextInt(20)
                val cy = 6.0 + rng.nextInt(20)
                ellipse(cx, cy, 3.5, 2.0, 'D')
                ellipse(cx, cy - 0.5, 3.0, 1.5, 'd')
            }
        }
    }
}

/** Crossed swords marking a finished square, whose fight can be watched again. */
internal object BattleIcon {
    private val palette = mapOf(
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

/** Terrain tiles as images, one per square, built on first use and kept. */
internal object TerrainImages {
    private val cache = HashMap<Int, ImageBitmap>()

    operator fun get(seed: Int): ImageBitmap = cache.getOrPut(seed) {
        RpgTerrainArt.grid(seed).toImageBitmap { c -> RpgTerrainArt.palette[c]?.let { Color(it) } }
    }
}
