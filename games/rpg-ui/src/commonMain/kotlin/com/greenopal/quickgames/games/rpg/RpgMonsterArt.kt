package com.greenopal.quickgames.games.rpg

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.greenopal.quickgames.core.ui.PixelGrid
import com.greenopal.quickgames.core.ui.toImageBitmap

/** Each monster's portrait as an image, built on first use and kept. */
internal object MonsterImages {
    private val cache = HashMap<String, ImageBitmap>()

    operator fun get(monsterId: String): ImageBitmap = cache.getOrPut(monsterId) {
        val art = RpgMonsterArt.byId.getValue(monsterId)
        art.grid().toImageBitmap { c -> art.palette[c]?.let { Color(it) } }
    }
}

/**
 * One monster's 32x32 portrait: how to draw it and the colour of each letter it uses. Every
 * portrait gets a soft ground shadow under it, so it stands out from the grass it is drawn on.
 */
internal class MonsterArt(colours: Map<Char, Long>, val draw: PixelGrid.() -> Unit) {
    val palette: Map<Char, Long> = colours + (SHADOW to SHADOW_COLOUR)

    fun grid(): PixelGrid {
        val grid = PixelGrid(ART_SIZE).apply(draw).outlined()
        val shadow = PixelGrid(ART_SIZE).apply { ellipse(16.0, 30.0, 11.0, 1.8, SHADOW) }
        for (i in grid.cells.indices) {
            if (grid.cells[i] == PixelGrid.EMPTY) grid.cells[i] = shadow.cells[i]
        }
        return grid
    }
}

internal const val ART_SIZE = 32

private const val OUTLINE = 0xFF0B0B14
private const val SHADOW = 'z'
private const val SHADOW_COLOUR = 0x70000000L

/**
 * Pixel portraits for every monster in [RpgContent.monsters], keyed by monster id. They face the
 * viewer or the left. Letters a/b/c are the body's light, mid and dark shades; the rest are set
 * per monster. Tier 1 creatures are small in the frame and tier 4 ones fill it.
 */
internal object RpgMonsterArt {

    val byId: Map<String, MonsterArt> = mapOf(
        "ooze" to MonsterArt(
            mapOf('a' to 0xFFC8F4FF, 'b' to 0xFF6AD0F4, 'c' to 0xFF3A8EC0, 'w' to 0xFFF4FFFF, 'k' to OUTLINE)
        ) {
            sphere(16.0, 23.0, 11.0, 7.0, 'a', 'b', 'c')
            sphere(16.0, 17.0, 6.0, 5.0, 'a', 'b', 'c')
            sphere(15.0, 12.5, 2.5, 2.5, 'a', 'b', 'c')
            rect(5, 29, 22, 1, 'c')
            rect(11, 15, 2, 2, 'w')
            rect(10, 18, 1, 2, 'w')
            ellipse(12.5, 21.0, 2.0, 2.0, 'w')
            ellipse(19.5, 21.0, 2.0, 2.0, 'w')
            rect(13, 21, 1, 2, 'k')
            rect(20, 21, 1, 2, 'k')
            line(14, 25, 18, 25, 'c')
            rect(6, 26, 1, 2, 'c')
            rect(25, 25, 1, 3, 'c')
        },
        "cave-bat" to MonsterArt(
            mapOf('a' to 0xFF9A8FC0, 'b' to 0xFF5B4F80, 'c' to 0xFF362C52, 'e' to 0xFFFF5A5A, 'w' to 0xFFF4F0E8, 'k' to OUTLINE)
        ) {
            polygon('b', 14, 13, 8, 9, 2, 11, 3, 16, 6, 15, 8, 19, 10, 17, 14, 20)
            line(14, 13, 8, 9, 'c')
            line(9, 11, 3, 16, 'c')
            line(11, 14, 8, 19, 'c')
            polygon('b', 13, 11, 13, 6, 15, 10)
            rect(14, 8, 1, 2, 'c')
            mirror()
            sphere(16.0, 16.0, 4.0, 5.0, 'a', 'b', 'c')
            rect(13, 14, 2, 1, 'e')
            rect(18, 14, 2, 1, 'e')
            put(15, 19, 'w')
            put(17, 19, 'w')
            line(14, 21, 13, 24, 'c')
            line(18, 21, 19, 24, 'c')
        },
        "sewer-rat" to MonsterArt(
            mapOf(
                'a' to 0xFFB0A088, 'b' to 0xFF7A6A58, 'c' to 0xFF4A3E32, 'x' to 0xFFE8A0A0,
                'e' to 0xFFFF4040, 'w' to 0xFFF4F0E0, 'k' to OUTLINE
            )
        ) {
            line(26, 25, 30, 21, 'x')
            line(30, 21, 29, 15, 'x')
            sphere(19.0, 22.0, 8.5, 6.0, 'a', 'b', 'c')
            polygon('b', 12, 18, 4, 21, 3, 23, 12, 25)
            sphere(11.0, 20.0, 4.5, 4.0, 'a', 'b', 'c')
            sphere(12.0, 15.0, 2.5, 3.0, 'a', 'b', 'c')
            rect(12, 14, 1, 2, 'x')
            put(3, 22, 'x')
            rect(9, 19, 1, 1, 'e')
            put(5, 24, 'w')
            shaded(11, 26, 3, 3, 'b', 'c', 'c')
            shaded(21, 26, 3, 3, 'b', 'c', 'c')
            line(5, 21, 2, 19, 'c')
            line(5, 22, 1, 22, 'c')
        },
        "bonewalker" to MonsterArt(
            mapOf(
                'a' to 0xFFF4F0E0, 'b' to 0xFFD8D0B4, 'c' to 0xFF9A9078, 'e' to 0xFF6BC8F8,
                'm' to 0xFFC0C0D0, 'M' to 0xFF707084, 'k' to OUTLINE
            )
        ) {
            line(16, 13, 16, 23, 'b')
            for (y in 15..21 step 2) line(12, y, 20, y, 'b')
            shaded(13, 22, 7, 2, 'a', 'b', 'c')
            line(14, 24, 13, 30, 'b')
            line(18, 24, 19, 30, 'b')
            line(11, 15, 8, 22, 'b')
            line(21, 15, 24, 21, 'b')
            line(25, 4, 25, 20, 'm')
            put(25, 3, 'm')
            line(26, 5, 26, 19, 'M')
            rect(23, 20, 5, 1, 'M')
            rect(25, 21, 1, 3, 'c')
            sphere(16.0, 8.0, 5.0, 5.0, 'a', 'b', 'c')
            rect(13, 7, 2, 2, 'k')
            rect(18, 7, 2, 2, 'k')
            put(13, 7, 'e')
            put(18, 7, 'e')
            put(16, 10, 'c')
            rect(13, 12, 6, 2, 'b')
            for (x in 13..18 step 2) put(x, 12, 'c')
        },
        "dire-wolf" to MonsterArt(
            mapOf(
                'a' to 0xFFB8C0D0, 'b' to 0xFF6E7890, 'c' to 0xFF3C4458, 'e' to 0xFFF8D878,
                'w' to 0xFFF4F4F4, 'r' to 0xFFB03040, 'k' to OUTLINE
            )
        ) {
            polygon('b', 26, 16, 31, 10, 30, 19)
            shaded(11, 22, 3, 7, 'b', 'c', 'c')
            shaded(24, 22, 3, 7, 'b', 'c', 'c')
            sphere(19.0, 19.0, 9.0, 6.0, 'a', 'b', 'c')
            for (x in 14..24 step 3) line(x, 13, x + 2, 11, 'c')
            sphere(10.0, 15.0, 5.0, 5.0, 'a', 'b', 'c')
            polygon('b', 6, 14, 1, 16, 1, 18, 7, 19)
            polygon('r', 2, 18, 7, 19, 7, 20, 3, 20)
            polygon('b', 9, 11, 11, 5, 13, 11)
            rect(11, 8, 1, 2, 'c')
            rect(7, 13, 2, 1, 'e')
            put(1, 16, 'k')
            put(3, 18, 'w')
            put(6, 18, 'w')
            put(4, 20, 'w')
        },
        "imp" to MonsterArt(
            mapOf(
                'a' to 0xFFFF8A6A, 'b' to 0xFFD84A3A, 'c' to 0xFF8A2A2A, 'x' to 0xFFF4E8C8,
                'e' to 0xFFF8F060, 'w' to 0xFFFFFFFF, 'k' to OUTLINE
            )
        ) {
            polygon('c', 12, 17, 4, 11, 3, 18, 6, 17, 7, 21, 12, 21)
            shaded(13, 24, 2, 5, 'b', 'c', 'c')
            line(11, 8, 9, 3, 'x', 2)
            mirror()
            line(20, 24, 26, 26, 'c')
            line(26, 26, 27, 21, 'c')
            polygon('b', 26, 20, 29, 21, 27, 18)
            sphere(16.0, 20.0, 5.0, 5.0, 'a', 'b', 'c')
            sphere(16.0, 11.0, 6.0, 5.0, 'a', 'b', 'c')
            rect(12, 10, 2, 1, 'e')
            rect(18, 10, 2, 1, 'e')
            line(13, 13, 19, 13, 'w')
            put(13, 14, 'c')
            put(19, 14, 'c')
        },
        "stone-golem" to MonsterArt(
            mapOf(
                'a' to 0xFFB8B0A4, 'b' to 0xFF847C72, 'c' to 0xFF4E4842, 'x' to 0xFF7CA850,
                'e' to 0xFF6BE8F8, 'k' to OUTLINE
            )
        ) {
            shaded(8, 23, 7, 7, 'a', 'b', 'c')
            shaded(3, 11, 6, 12, 'a', 'b', 'c')
            shaded(2, 22, 8, 6, 'a', 'b', 'c')
            mirror()
            shaded(7, 10, 18, 14, 'a', 'b', 'c')
            shaded(11, 3, 10, 8, 'a', 'b', 'c')
            rect(13, 6, 2, 1, 'e')
            rect(17, 6, 2, 1, 'e')
            line(16, 13, 16, 19, 'e')
            line(13, 16, 19, 16, 'e')
            line(9, 12, 11, 15, 'c')
            line(22, 19, 20, 22, 'c')
            line(4, 14, 6, 16, 'c')
            rect(11, 3, 4, 1, 'x')
            rect(7, 10, 3, 1, 'x')
            rect(25, 11, 2, 1, 'x')
            rect(18, 23, 3, 1, 'x')
        },
        "wraith" to MonsterArt(
            mapOf(
                'a' to 0xFFC8D8F0, 'b' to 0xFF7C90B8, 'c' to 0xFF3E4A70, 'd' to 0xFF0A0A16,
                'e' to 0xFF7BF8C8, 'k' to OUTLINE
            )
        ) {
            polygon('b', 7, 17, 16, 17, 16, 27, 12, 30, 9, 26, 5, 29)
            line(8, 18, 2, 23, 'a', 2)
            line(3, 23, 1, 26, 'a')
            line(4, 24, 3, 27, 'a')
            polygon('b', 16, 2, 8, 8, 7, 18, 16, 18)
            mirror()
            polygon('a', 15, 3, 9, 8, 8, 17, 10, 17, 11, 9)
            line(16, 20, 16, 27, 'c')
            line(12, 20, 11, 27, 'c')
            line(20, 20, 21, 27, 'c')
            ellipse(16.0, 11.0, 4.0, 5.0, 'd')
            rect(14, 10, 1, 2, 'e')
            rect(18, 10, 1, 2, 'e')
        },
        "black-knight" to MonsterArt(
            mapOf(
                'a' to 0xFF7A7A94, 'b' to 0xFF3E3E52, 'c' to 0xFF1E1E2C, 'm' to 0xFFD8DCE8,
                'M' to 0xFF8088A0, 'x' to 0xFFC83838, 'e' to 0xFFFF4A3A, 'k' to OUTLINE
            )
        ) {
            shaded(12, 23, 3, 7, 'a', 'b', 'c')
            shaded(17, 23, 3, 7, 'a', 'b', 'c')
            shaded(11, 13, 11, 11, 'a', 'b', 'c')
            rect(11, 21, 11, 1, 'M')
            line(25, 4, 25, 21, 'm', 2)
            line(26, 5, 26, 21, 'M')
            rect(22, 22, 8, 1, 'M')
            rect(25, 23, 2, 3, 'c')
            sphere(22.0, 14.0, 3.5, 2.5, 'a', 'b', 'c')
            polygon('x', 16, 2, 20, 0, 22, 2, 18, 4)
            sphere(16.0, 8.0, 5.0, 6.0, 'a', 'b', 'c')
            rect(12, 8, 9, 1, 'c')
            rect(13, 8, 3, 1, 'e')
            rect(17, 8, 3, 1, 'e')
            line(16, 10, 16, 13, 'c')
            polygon('b', 2, 13, 11, 13, 11, 22, 7, 27, 2, 22)
            polygon('a', 3, 14, 10, 14, 10, 15, 3, 15)
            line(6, 16, 6, 24, 'x')
            line(4, 18, 9, 18, 'x')
            sphere(10.0, 14.0, 3.5, 2.5, 'a', 'b', 'c')
        },
        "wyrm" to MonsterArt(
            mapOf(
                'a' to 0xFFFFB08A, 'b' to 0xFFF2684E, 'c' to 0xFFB03A34, 'm' to 0xFFD85A48, 'M' to 0xFF9A3038,
                'x' to 0xFFF0DC8A, 'X' to 0xFFB8963A, 'w' to 0xFFF4ECD8, 'W' to 0xFFA89A78,
                'e' to 0xFFFFE040, 'f' to 0xFFF8903A, 'k' to OUTLINE
            )
        ) {
            // Wings spread behind, drawn on the left and mirrored.
            polygon('M', 12, 11, 2, 1, 0, 6, 0, 17, 3, 15, 4, 21, 7, 18, 9, 22, 12, 19)
            polygon('m', 11, 12, 3, 3, 2, 14, 4, 13, 5, 18, 8, 16, 10, 19)
            line(3, 2, 1, 16, 'c')
            line(3, 2, 4, 20, 'c')
            line(3, 2, 9, 21, 'c')
            line(12, 11, 3, 2, 'b', 2)
            put(2, 0, 'w')
            put(1, 1, 'w')
            // Haunches and clawed feet.
            sphere(9.0, 26.0, 4.0, 4.0, 'a', 'b', 'c')
            rect(5, 29, 6, 2, 'c')
            put(5, 30, 'w')
            put(7, 30, 'w')
            put(9, 30, 'w')
            mirror()
            // Tail curling round the front.
            line(20, 30, 27, 30, 'b', 2)
            line(27, 30, 30, 26, 'b', 2)
            polygon('c', 29, 26, 31, 22, 31, 27)
            // Body with a plated belly.
            sphere(15.5, 22.0, 7.0, 7.5, 'a', 'b', 'c')
            ellipse(15.5, 23.0, 3.5, 6.0, 'x')
            for (y in 19..27 step 2) rect(13, y, 6, 1, 'X')
            // Neck and head, facing the viewer.
            rect(13, 11, 5, 8, 'b')
            rect(13, 11, 1, 8, 'a')
            rect(17, 11, 1, 8, 'c')
            rect(15, 11, 2, 8, 'x')
            polygon('c', 10, 9, 5, 7, 9, 12)
            polygon('c', 21, 9, 26, 7, 22, 12)
            sphere(15.5, 7.5, 6.0, 5.0, 'a', 'b', 'c')
            sphere(15.5, 11.0, 3.5, 3.0, 'a', 'b', 'c')
            line(11, 4, 7, 0, 'w', 2)
            line(20, 4, 24, 0, 'w', 2)
            put(11, 5, 'W')
            put(20, 5, 'W')
            line(11, 6, 14, 7, 'c')
            line(20, 6, 17, 7, 'c')
            rect(11, 7, 3, 2, 'e')
            rect(18, 7, 3, 2, 'e')
            rect(12, 7, 1, 2, 'k')
            rect(19, 7, 1, 2, 'k')
            put(14, 11, 'k')
            put(17, 11, 'k')
            rect(13, 13, 6, 1, 'c')
            put(13, 14, 'w')
            put(18, 14, 'w')
            put(13, 10, 'f')
            put(18, 10, 'f')
        },
        "lich" to MonsterArt(
            mapOf(
                'a' to 0xFFA070D8, 'b' to 0xFF6A3EA0, 'c' to 0xFF3A1E5C, 'm' to 0xFFECE6D0,
                'M' to 0xFFA89E80, 'x' to 0xFFF8D878, 'e' to 0xFF7CF8A0, 'E' to 0xFFE0FFE8,
                't' to 0xFF6A4A30, 'd' to 0xFF141420, 'k' to OUTLINE
            )
        ) {
            line(27, 6, 27, 30, 't', 2)
            polygon('b', 10, 13, 22, 13, 27, 30, 5, 30)
            polygon('a', 10, 13, 13, 13, 9, 30, 5, 30)
            line(16, 14, 16, 29, 'x')
            rect(5, 29, 23, 1, 'x')
            polygon('c', 9, 12, 23, 12, 21, 16, 11, 16)
            sphere(7.0, 20.0, 2.0, 2.0, 'm', 'm', 'M')
            sphere(26.0, 19.0, 2.0, 2.0, 'm', 'm', 'M')
            sphere(27.0, 4.0, 3.5, 3.5, 'E', 'e', 'b')
            ellipse(16.0, 9.0, 7.5, 7.0, 'c')
            sphere(16.0, 9.0, 4.5, 5.0, 'm', 'm', 'M')
            rect(13, 7, 3, 3, 'd')
            rect(17, 7, 3, 3, 'd')
            put(14, 8, 'e')
            put(18, 8, 'e')
            rect(15, 11, 2, 1, 'd')
            rect(14, 13, 5, 1, 'M')
            put(15, 13, 'd')
            put(17, 13, 'd')
            rect(11, 2, 11, 2, 'x')
            put(11, 1, 'x')
            put(16, 0, 'x')
            put(16, 1, 'x')
            put(21, 1, 'x')
            put(16, 2, 'e')
        },
        "ogre-lord" to MonsterArt(
            mapOf(
                'a' to 0xFFF4D0A0, 'b' to 0xFFD8A870, 'c' to 0xFF9A6A40, 'w' to 0xFFF4F0E0,
                'x' to 0xFF5A3A28, 'X' to 0xFF3A2418, 'm' to 0xFFB0B0C0, 'e' to 0xFFC02828, 'k' to OUTLINE
            )
        ) {
            shaded(8, 25, 6, 6, 'b', 'c', 'c')
            shaded(18, 25, 6, 6, 'b', 'c', 'c')
            sphere(16.0, 20.0, 11.0, 8.0, 'a', 'b', 'c')
            sphere(17.0, 23.0, 6.0, 4.0, 'a', 'a', 'b')
            shaded(7, 25, 18, 3, 'x', 'x', 'X')
            sphere(5.0, 19.0, 3.5, 6.0, 'a', 'b', 'c')
            line(27, 6, 28, 26, 'x', 3)
            line(29, 7, 30, 24, 'X')
            put(26, 9, 'm')
            put(31, 12, 'm')
            put(26, 15, 'm')
            put(31, 18, 'm')
            sphere(27.0, 21.0, 3.5, 3.0, 'a', 'b', 'c')
            sphere(15.0, 9.0, 6.0, 5.0, 'a', 'b', 'c')
            rect(10, 7, 11, 1, 'c')
            rect(12, 8, 2, 1, 'e')
            rect(17, 8, 2, 1, 'e')
            rect(12, 12, 1, 2, 'w')
            rect(18, 12, 1, 2, 'w')
            line(13, 12, 17, 12, 'c')
            rect(10, 3, 11, 2, 'm')
            put(10, 2, 'm')
            put(15, 1, 'm')
            put(15, 2, 'm')
            put(20, 2, 'm')
        }
    ) + moreMonsterArt
}
