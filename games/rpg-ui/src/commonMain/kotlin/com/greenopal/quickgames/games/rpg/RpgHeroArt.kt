package com.greenopal.quickgames.games.rpg

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.greenopal.quickgames.core.ui.PixelGrid
import com.greenopal.quickgames.core.ui.toImageBitmap

/**
 * Hero portraits that show what each hero has equipped. The weapon, armour and charm each change
 * the picture, and an item's tier sets its metal: bronze, iron, steel, then enchanted. Your hero
 * wears green and faces right; the opponent wears red and faces left, so the two face each other.
 */
internal object RpgHeroArt {

    private val metals = listOf(
        0xFFFFD890 to 0xFFC07A30,
        0xFFC4C4D0 to 0xFF6A6A7C,
        0xFFEAF2FF to 0xFF8A96B8,
        0xFFB8FFF4 to 0xFF3AB0C0
    )

    private fun metal(tier: Int?) = metals[((tier ?: 1) - 1).coerceIn(0, metals.size - 1)]

    fun palette(mine: Boolean, weapon: Item?, armor: Item?): Map<Char, Long> {
        val (armorLight, armorDark) = metal(armor?.tier)
        val (weaponLight, weaponDark) = metal(weapon?.tier)
        val cloth = if (mine) {
            listOf(0xFFC8F8BA, 0xFF7BE87B, 0xFF3E9450)
        } else {
            listOf(0xFFFFC4B0, 0xFFF87858, 0xFFA63E2C)
        }
        val hair = if (mine) 0xFF7A4A28 to 0xFF3A2214 else 0xFF3A3650 to 0xFF16141E
        return mapOf(
            'a' to cloth[0], 'b' to cloth[1], 'c' to cloth[2],
            's' to 0xFFF0C090, 'S' to 0xFFB87A50, 'h' to hair.first, 'H' to hair.second, 'e' to 0xFF1A1420,
            'm' to armorLight, 'M' to armorDark, 'n' to weaponLight, 'N' to weaponDark,
            'l' to 0xFF8A5A34, 'L' to 0xFF4A3020, 't' to 0xFF6A4428,
            'x' to 0xFF7BF8E8, 'X' to 0xFF2AA8B8, 'w' to 0xFFF4F0E0, 'k' to 0xFF0B0B14
        )
    }

    /** The portrait facing right, before turning and outlining. */
    fun grid(weapon: Item?, armor: Item?, charm: Item?): PixelGrid = PixelGrid(ART_SIZE).apply {
        // Cape and back limbs.
        polygon('c', 10, 12, 13, 12, 10, 27, 5, 27)
        shaded(12, 21, 4, 7, 'b', 'c', 'c')
        shaded(9, 13, 3, 7, 'b', 'c', 'c')
        put(10, 20, 's')
        // Front leg, boots and tunic.
        shaded(17, 21, 4, 7, 'a', 'b', 'c')
        shaded(11, 27, 6, 3, 'l', 'L', 'L')
        shaded(17, 27, 7, 3, 'l', 'L', 'L')
        shaded(11, 12, 11, 10, 'a', 'b', 'c')
        rect(11, 19, 11, 2, 'L')
        rect(16, 19, 2, 2, 'l')

        when (armor?.archetype) {
            "PLATE" -> {
                shaded(11, 12, 11, 8, 'm', 'M', 'M')
                rect(13, 13, 6, 1, 'm')
                line(16, 14, 16, 18, 'M')
                sphere(11.0, 13.0, 3.0, 2.5, 'm', 'm', 'M')
                sphere(21.0, 13.0, 3.0, 2.5, 'm', 'm', 'M')
            }
            "SPIKED_MAIL" -> {
                for (y in 12..18) for (x in 11..21) put(x, y, if ((x + y) % 2 == 0) 'm' else 'M')
                sphere(11.0, 13.0, 2.5, 2.0, 'M', 'M', 'M')
                sphere(21.0, 13.0, 2.5, 2.0, 'M', 'M', 'M')
                for ((x, y) in listOf(9 to 11, 11 to 10, 21 to 10, 23 to 11)) put(x, y, 'w')
            }
        }

        when (charm?.archetype) {
            "WIND_CHARM" -> {
                line(14, 12, 16, 14, 'L')
                line(18, 12, 16, 14, 'L')
                rect(15, 14, 2, 2, 'x')
                put(15, 14, 'X')
            }
            "FANG_CHARM" -> {
                line(13, 12, 19, 12, 'L')
                for (x in listOf(14, 16, 18)) rect(x, 13, 1, 2, 'w')
            }
        }

        // Head, hair and a helmet once the plate is good enough.
        sphere(16.0, 7.0, 4.5, 5.0, 's', 's', 'S')
        ellipse(15.0, 4.0, 5.0, 3.0, 'h')
        rect(11, 4, 3, 6, 'h')
        rect(11, 9, 2, 1, 'H')
        put(14, 8, 'S')
        rect(18, 7, 1, 2, 'e')
        put(19, 10, 'S')
        if (armor?.archetype == "PLATE" && armor.tier >= 3) {
            sphere(15.5, 4.5, 5.5, 4.0, 'm', 'm', 'M')
            rect(10, 6, 2, 4, 'M')
            line(15, 0, 12, 1, 'c', 2)
        }

        // Front arm, then the weapon in hand.
        shaded(19, 13, 3, 6, 'a', 'b', 'c')
        if (armor?.archetype == "PLATE") shaded(19, 13, 3, 3, 'm', 'M', 'M')
        when (weapon?.archetype) {
            "BROADSWORD" -> {
                line(23, 3, 23, 17, 'n', 2)
                line(24, 4, 24, 17, 'N')
                put(23, 2, 'n')
                rect(20, 18, 7, 1, 'N')
                rect(23, 19, 2, 3, 't')
                put(23, 22, 'N')
            }
            "RAVAGER_AXE" -> {
                line(24, 5, 22, 24, 't', 2)
                polygon('n', 24, 4, 30, 2, 31, 10, 25, 10)
                line(30, 2, 31, 10, 'N')
                polygon('N', 22, 5, 19, 4, 22, 8)
            }
        }
        rect(21, 18, 2, 2, 's')
        put(22, 19, 'S')
    }
}

/** Hero portraits as images, built on first use for each look and kept. */
internal object HeroImages {
    private val cache = HashMap<String, ImageBitmap>()

    /** [mine] picks the team colours; by default yours faces right and the opponent's faces left. */
    fun get(hero: Hero, mine: Boolean, faceRight: Boolean = mine): ImageBitmap {
        val weapon = hero.itemIn(RpgContent.WEAPON)
        val armor = hero.itemIn(RpgContent.ARMOR)
        val charm = hero.itemIn(RpgContent.CHARM)
        val key = "$mine:$faceRight:$weapon:$armor:$charm"
        return cache.getOrPut(key) {
            val grid = RpgHeroArt.grid(weapon, armor, charm).let { if (faceRight) it else it.flipped() }.outlined()
            val palette = RpgHeroArt.palette(mine, weapon, armor)
            grid.toImageBitmap { c -> palette[c]?.let { Color(it) } }
        }
    }
}
