package com.greenopal.quickgames.games.rpg

import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RpgMonsterArtTest {

    /** Draws [argb] over what is already at (x, y), honouring its alpha, as the game does. */
    private fun BufferedImage.blend(x: Int, y: Int, argb: Long) {
        val a = ((argb shr 24) and 0xFF) / 255.0
        val under = getRGB(x, y)
        fun channel(shift: Int): Int {
            val top = ((argb shr shift) and 0xFF).toInt()
            val bottom = (under shr shift) and 0xFF
            return (top * a + bottom * (1 - a)).toInt()
        }
        setRGB(x, y, (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0))
    }

    @Test
    fun everyMonsterHasArtWithAColourForEveryLetter() {
        assertEquals(RpgContent.monsters.map { it.id }.toSet(), RpgMonsterArt.byId.keys)
        for ((id, art) in RpgMonsterArt.byId) {
            val grid = art.grid()
            val missing = grid.letters() - art.palette.keys
            assertTrue(missing.isEmpty(), "$id has no colour for $missing")
            assertTrue(grid.letters().size > 3, "$id is empty")
        }
    }

    /** Writes build/rpg-monsters.png, every portrait at 4x in tier order, to look the art over. */
    @Test
    fun writePreviewSheet() {
        val scale = 4
        val cell = ART_SIZE * scale + 16
        val monsters = RpgContent.monsters
        val columns = 3
        val rows = (monsters.size + columns - 1) / columns
        val sheet = BufferedImage(columns * cell, rows * cell, BufferedImage.TYPE_INT_ARGB)
        val tierColours = listOf(0xFF7BE87B, 0xFF6BC8F8, 0xFFF8D878, 0xFFF87858)
        for (y in 0 until sheet.height) for (x in 0 until sheet.width) sheet.setRGB(x, y, 0xFF1B1B2F.toInt())
        monsters.forEachIndexed { i, monster ->
            val art = RpgMonsterArt.byId.getValue(monster.id)
            val grid = art.grid()
            val ox = (i % columns) * cell + 8
            val oy = (i / columns) * cell + 8
            val frame = tierColours[monster.tier - 1].toInt()
            for (d in 0 until ART_SIZE * scale + 4) {
                sheet.setRGB(ox - 2 + d, oy - 2, frame)
                sheet.setRGB(ox - 2 + d, oy + ART_SIZE * scale + 1, frame)
                sheet.setRGB(ox - 2, oy - 2 + d, frame)
                sheet.setRGB(ox + ART_SIZE * scale + 1, oy - 2 + d, frame)
            }
            for (y in 0 until ART_SIZE) for (x in 0 until ART_SIZE) {
                val c = grid[x, y]
                if (c == '.') continue
                val argb = art.palette.getValue(c)
                for (j in 0 until scale) for (k in 0 until scale) sheet.blend(ox + x * scale + k, oy + y * scale + j, argb)
            }
        }
        val out = File("build/rpg-monsters.png")
        out.parentFile.mkdirs()
        ImageIO.write(sheet, "png", out)
    }

    /** Writes build/rpg-board.png: a 5x5 map of terrain with monsters and tier pips, as in the game. */
    @Test
    fun writeBoardPreview() {
        val scale = 3
        val side = ART_SIZE * scale
        val n = RpgContent.GRID_SIZE
        val sheet = BufferedImage(n * side, n * side, BufferedImage.TYPE_INT_ARGB)
        val tierColours = listOf(0xFF7BE87B, 0xFF6BC8F8, 0xFFF8D878, 0xFFF87858)
        fun paint(grid: com.greenopal.quickgames.core.ui.PixelGrid, palette: Map<Char, Long>, ox: Int, oy: Int, inset: Int) {
            val inner = side - 2 * inset
            for (py in 0 until inner) for (px in 0 until inner) {
                val c = grid[px * ART_SIZE / inner, py * ART_SIZE / inner]
                if (c != '.') sheet.blend(ox + inset + px, oy + inset + py, palette.getValue(c))
            }
        }
        for (i in 0 until n * n) {
            val ox = (i % n) * side
            val oy = (i / n) * side
            paint(RpgTerrainArt.grid(i), RpgTerrainArt.palette, ox, oy, 0)
            val monster = RpgContent.monsters[(i * 5) % RpgContent.monsters.size]
            val art = RpgMonsterArt.byId.getValue(monster.id)
            if (i % 4 == 0) {
                // A finished square: darkened, faded monster, crossed swords in the corner.
                for (y in 0 until side) for (x in 0 until side) sheet.blend(ox + x, oy + y, 0x73000000)
                val faded = art.palette.mapValues { (_, argb) -> (argb and 0xFFFFFF) or 0x33000000 }
                paint(art.grid(), faded, ox, oy, 8)
                val icon = BattleIcon.grid()
                val iconPalette = mapOf('s' to 0xFFE8ECF4, 'S' to 0xFF9AA0B4, 'g' to 0xFFF8D878, 'h' to 0xFF8A5A34, 'k' to 0xFF0B0B14)
                for (y in 0 until 12 * 2) for (x in 0 until 12 * 2) {
                    val c = icon[x / 2, y / 2]
                    if (c != '.') sheet.blend(ox + side - 28 + x, oy + 4 + y, iconPalette.getValue(c))
                }
                continue
            }
            paint(art.grid(), art.palette, ox, oy, 8)
            repeat(monster.tier) { p ->
                for (y in 0 until 8) for (x in 0 until 8) {
                    val edge = x == 0 || y == 0 || x == 7 || y == 7
                    sheet.setRGB(ox + 3 + p * 10 + x, oy + 3 + y, if (edge) 0xFF0F0F1B.toInt() else tierColours[monster.tier - 1].toInt())
                }
            }
        }
        ImageIO.write(sheet, "png", File("build/rpg-board.png"))
    }

    private val loadouts = listOf(
        listOf<Item?>(null, null, null),
        listOf(Item("BROADSWORD", 1), Item("PLATE", 1), Item("WIND_CHARM", 1)),
        listOf(Item("RAVAGER_AXE", 2), Item("SPIKED_MAIL", 2), Item("FANG_CHARM", 2)),
        listOf(Item("BROADSWORD", 3), Item("PLATE", 3), Item("FANG_CHARM", 3)),
        listOf(Item("RAVAGER_AXE", 4), Item("PLATE", 4), Item("WIND_CHARM", 4)),
        listOf(Item("BROADSWORD", 4), Item("SPIKED_MAIL", 4), null)
    )

    @Test
    fun everyHeroLookHasAColourForEveryLetter() {
        for ((weapon, armor, charm) in loadouts) for (mine in listOf(true, false)) {
            val grid = RpgHeroArt.grid(weapon, armor, charm).outlined()
            val missing = grid.letters() - RpgHeroArt.palette(mine, weapon, armor).keys
            assertTrue(missing.isEmpty(), "$weapon $armor $charm has no colour for $missing")
        }
    }

    /** Writes build/rpg-heroes.png: each loadout in a row, yours facing the opponent's. */
    @Test
    fun writeHeroPreviewSheet() {
        val scale = 4
        val cell = ART_SIZE * scale + 16
        val sheet = BufferedImage(2 * cell, loadouts.size * cell, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until sheet.height) for (x in 0 until sheet.width) sheet.setRGB(x, y, 0xFF1B1B2F.toInt())
        loadouts.forEachIndexed { row, (weapon, armor, charm) ->
            for ((column, mine) in listOf(true, false).withIndex()) {
                val base = RpgHeroArt.grid(weapon, armor, charm)
                val grid = (if (mine) base else base.flipped()).outlined()
                val palette = RpgHeroArt.palette(mine, weapon, armor)
                for (y in 0 until ART_SIZE) for (x in 0 until ART_SIZE) {
                    val c = grid[x, y]
                    if (c == '.') continue
                    val argb = palette.getValue(c).toInt()
                    for (j in 0 until scale) for (k in 0 until scale) {
                        sheet.setRGB(column * cell + 8 + x * scale + k, row * cell + 8 + y * scale + j, argb)
                    }
                }
            }
        }
        ImageIO.write(sheet, "png", File("build/rpg-heroes.png"))
    }
}
