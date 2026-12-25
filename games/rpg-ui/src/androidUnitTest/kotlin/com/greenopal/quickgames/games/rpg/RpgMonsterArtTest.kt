package com.greenopal.quickgames.games.rpg

import com.greenopal.quickgames.core.engine.SeededRng
import com.greenopal.quickgames.core.ui.PixelGrid
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.hypot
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
        val columns = 6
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

    @Test
    fun everyMapHasAColourForEveryLetterAndNoRoadThroughAnotherPlace() {
        for (map in RpgMaps.all) for (seed in 1L..5L) {
            val art = RpgWorldArt.of(map)
            val roads = map.generateRoads(SeededRng(seed))
            val grid = art.grid(roads)
            assertTrue(PixelGrid.EMPTY !in grid.cells, "${map.id} seed $seed has holes in the map")
            assertEquals(emptySet(), grid.letters() - RpgWorldArt.palette.keys)
            for (road in roads) for ((x, y) in art.roadPoints(road)) {
                for ((id, site) in map.sites.withIndex()) {
                    if (id == road.a || id == road.b) continue
                    val away = hypot((site.x - x).toDouble(), (site.y - y).toDouble())
                    assertTrue(away > MARKER_SIZE / 2.0, "${map.id}: road ${road.a}-${road.b} runs into ${site.name}")
                }
            }
        }
    }

    /** Writes build/rpg-world-<map>.png for each map: a new game with its monsters and both heroes. */
    @Test
    fun writeWorldPreviews() = RpgMaps.all.forEach { writeWorldPreview(it) }

    private fun writeWorldPreview(map: RpgMap) {
        val scale = 3
        val side = map.size.side * scale
        val sheet = BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB)
        val tierColours = listOf(0xFF7BE87B, 0xFF6BC8F8, 0xFFF8D878, 0xFFF87858)
        fun paint(grid: PixelGrid, palette: Map<Char, Long>, ox: Int, oy: Int, across: Int) {
            for (py in 0 until across) for (px in 0 until across) {
                val c = grid[px * grid.size / across, py * grid.size / across]
                if (c != PixelGrid.EMPTY && ox + px in 0 until side && oy + py in 0 until side) {
                    sheet.blend(ox + px, oy + py, palette.getValue(c))
                }
            }
        }
        val rng = SeededRng(7L)
        val places = map.generatePlaces(rng)
        paint(RpgWorldArt.of(map).grid(map.generateRoads(rng)), RpgWorldArt.palette, 0, 0, side)
        val marker = MARKER_SIZE * scale
        for (place in places) {
            val site = map.sites[place.id]
            val ox = site.x * scale - marker / 2
            val oy = (site.y - MARKER_LIFT) * scale - marker / 2
            val guard = place.guard()
            if (guard == null) {
                val mine = place.id == 0
                val hero = RpgHeroArt.grid(null, null, null).let { if (mine) it else it.flipped() }.outlined()
                paint(hero, RpgHeroArt.palette(mine, null, null), ox, oy, marker)
                continue
            }
            if (!place.isCastle) {
                val art = RpgMonsterArt.byId.getValue(guard.id)
                paint(art.grid(), art.palette, ox, oy, marker)
            }
            repeat(place.tier) { p ->
                for (y in 0 until 12) for (x in 0 until 12) {
                    val edge = x < 2 || y < 2 || x > 9 || y > 9
                    sheet.setRGB(ox + p * 14 + x, oy + y, if (edge) 0xFF0F0F1B.toInt() else tierColours[place.tier - 1].toInt())
                }
            }
        }
        ImageIO.write(sheet, "png", File("build/rpg-world-${map.id}.png"))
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
