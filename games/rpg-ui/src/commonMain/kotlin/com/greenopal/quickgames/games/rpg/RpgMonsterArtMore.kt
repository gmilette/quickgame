package com.greenopal.quickgames.games.rpg

import com.greenopal.quickgames.core.ui.PixelGrid

private const val OUTLINE = 0xFF0B0B14

/** The second set of portraits for [RpgMonsterArt], three more for each tier, drawn the same way. */
internal val moreMonsterArt: Map<String, MonsterArt> = mapOf(
    "cave-spider" to MonsterArt(
        mapOf('a' to 0xFFB08A6A, 'b' to 0xFF6E4E3A, 'c' to 0xFF3E2A20, 'e' to 0xFFFF5A4A, 'x' to 0xFFF0B040, 'w' to 0xFFF4F0E0, 'k' to OUTLINE)
    ) {
        line(11, 19, 6, 13, 'b')
        line(6, 13, 2, 18, 'c')
        line(11, 21, 4, 18, 'b')
        line(4, 18, 1, 25, 'c')
        line(11, 23, 6, 23, 'b')
        line(6, 23, 4, 29, 'c')
        line(12, 25, 9, 26, 'b')
        line(9, 26, 9, 30, 'c')
        mirror()
        sphere(15.5, 17.0, 6.5, 5.5, 'a', 'b', 'c')
        rect(15, 13, 2, 2, 'x')
        rect(14, 15, 4, 1, 'x')
        sphere(15.5, 23.0, 4.5, 4.0, 'a', 'b', 'c')
        rect(13, 22, 2, 2, 'e')
        rect(17, 22, 2, 2, 'e')
        put(12, 21, 'e')
        put(19, 21, 'e')
        rect(14, 26, 1, 2, 'w')
        rect(17, 26, 1, 2, 'w')
    },
    "goblin" to MonsterArt(
        mapOf(
            'a' to 0xFFB4DC6A, 'b' to 0xFF74A03C, 'c' to 0xFF456824, 'x' to 0xFF9A6238, 'X' to 0xFF5E3A20,
            'm' to 0xFFD8DCE8, 'M' to 0xFF8088A0, 'e' to 0xFFF8E04A, 'w' to 0xFFF4F0E0, 'k' to OUTLINE
        )
    ) {
        shaded(12, 25, 3, 5, 'b', 'b', 'c')
        shaded(17, 25, 3, 5, 'b', 'b', 'c')
        shaded(11, 18, 10, 9, 'x', 'x', 'X')
        rect(11, 23, 10, 1, 'X')
        line(9, 19, 7, 24, 'b', 2)
        line(21, 19, 24, 22, 'b', 2)
        line(26, 21, 29, 13, 'm', 2)
        line(28, 20, 30, 14, 'M')
        rect(24, 21, 4, 1, 'X')
        polygon('b', 11, 11, 2, 8, 10, 16)
        polygon('c', 10, 13, 5, 10, 10, 15)
        polygon('b', 20, 11, 29, 8, 21, 16)
        polygon('c', 21, 13, 26, 10, 21, 15)
        sphere(15.5, 13.0, 6.0, 5.5, 'a', 'b', 'c')
        rect(12, 12, 2, 2, 'e')
        rect(18, 12, 2, 2, 'e')
        put(13, 13, 'k')
        put(18, 13, 'k')
        rect(15, 13, 2, 3, 'c')
        line(13, 17, 18, 17, 'k')
        put(13, 16, 'w')
        put(18, 16, 'w')
    },
    "sporeling" to MonsterArt(
        mapOf(
            'a' to 0xFFF89ACC, 'b' to 0xFFC84A98, 'c' to 0xFF7E2A66, 'w' to 0xFFFFF4E4, 's' to 0xFFE8D4B0,
            'S' to 0xFFA88C68, 'k' to OUTLINE
        )
    ) {
        sphere(15.5, 16.0, 12.0, 9.0, 'a', 'b', 'c')
        rect(2, 19, 28, 8, PixelGrid.EMPTY)
        rect(5, 18, 22, 1, 'S')
        ellipse(10.0, 12.5, 2.2, 1.7, 'w')
        ellipse(18.0, 10.0, 2.4, 1.6, 'w')
        ellipse(23.5, 14.5, 1.6, 1.4, 'w')
        ellipse(15.0, 15.5, 1.3, 1.0, 'w')
        rect(11, 28, 3, 2, 'S')
        rect(18, 28, 3, 2, 'S')
        line(10, 23, 7, 21, 's', 2)
        line(21, 23, 23, 21, 's', 2)
        sphere(15.5, 23.5, 5.5, 5.5, 'w', 's', 'S')
        rect(11, 19, 10, 2, 'S')
        rect(13, 22, 1, 2, 'k')
        rect(18, 22, 1, 2, 'k')
        rect(15, 25, 2, 1, 'k')
    },
    "scorpion" to MonsterArt(
        mapOf(
            'a' to 0xFFF8D080, 'b' to 0xFFD0903C, 'c' to 0xFF80501E, 'e' to 0xFF9BF04A, 'k' to OUTLINE
        )
    ) {
        sphere(25.0, 21.0, 3.0, 3.0, 'a', 'b', 'c')
        sphere(28.0, 16.5, 2.6, 2.6, 'a', 'b', 'c')
        sphere(28.0, 11.5, 2.5, 2.5, 'a', 'b', 'c')
        sphere(25.0, 7.0, 2.5, 2.5, 'a', 'b', 'c')
        sphere(20.0, 5.0, 2.8, 2.5, 'a', 'b', 'c')
        polygon('e', 18, 5, 14, 10, 19, 7)
        for (x in 12..21 step 3) {
            line(x, 24, x - 2, 27, 'c')
            line(x - 2, 27, x - 2, 30, 'c')
        }
        sphere(18.0, 22.0, 7.5, 4.0, 'a', 'b', 'c')
        for (x in 15..22 step 3) line(x, 19, x, 25, 'c')
        sphere(11.0, 21.5, 4.0, 3.5, 'a', 'b', 'c')
        line(9, 19, 6, 16, 'b', 2)
        sphere(5.0, 13.0, 3.6, 3.6, 'a', 'b', 'c')
        polygon(PixelGrid.EMPTY, 3, 8, 5, 12, 7, 8)
        line(8, 23, 5, 24, 'b', 2)
        sphere(3.5, 24.0, 3.2, 2.6, 'a', 'b', 'c')
        rect(0, 24, 3, 1, 'k')
        rect(8, 20, 2, 1, 'e')
        put(11, 19, 'e')
    },
    "lizardfolk" to MonsterArt(
        mapOf(
            'a' to 0xFF8CE0B0, 'b' to 0xFF3E9A78, 'c' to 0xFF205A4A, 'y' to 0xFFECE0A0, 'Y' to 0xFFB8A468,
            'x' to 0xFFE86838, 't' to 0xFF7A5230, 'm' to 0xFFD8DCE8, 's' to 0xFFC88A50, 'S' to 0xFF8E5A30,
            'T' to 0xFF5A361C, 'e' to 0xFFFFE040, 'w' to 0xFFF4F0E0, 'k' to OUTLINE
        )
    ) {
        line(20, 25, 28, 28, 'b', 2)
        line(28, 28, 30, 23, 'c', 2)
        shaded(11, 24, 4, 6, 'a', 'b', 'c')
        shaded(17, 24, 4, 6, 'a', 'b', 'c')
        shaded(11, 13, 10, 12, 'a', 'b', 'c')
        rect(13, 14, 5, 10, 'y')
        for (y in 16..23 step 2) rect(13, y, 5, 1, 'Y')
        line(26, 5, 26, 30, 't')
        polygon('m', 26, 0, 24, 5, 28, 5)
        line(20, 15, 25, 19, 'b', 2)
        polygon('x', 13, 5, 18, 1, 19, 6)
        polygon('x', 18, 6, 22, 7, 20, 11)
        sphere(15.0, 8.5, 5.0, 4.5, 'a', 'b', 'c')
        polygon('b', 12, 7, 5, 8, 4, 11, 12, 12)
        line(5, 11, 12, 11, 'c')
        put(6, 12, 'w')
        put(9, 12, 'w')
        put(5, 8, 'k')
        rect(12, 7, 2, 2, 'e')
        put(12, 8, 'k')
        sphere(8.0, 20.0, 5.0, 6.0, 's', 'S', 'T')
        ellipse(8.0, 20.0, 1.5, 1.5, 'm')
    },
    "will-o-wisp" to MonsterArt(
        mapOf('a' to 0xFFF8FFE0, 'b' to 0xFF9CF06A, 'c' to 0xFF3CA850, 'd' to 0xFF1E6A44, 'k' to OUTLINE)
    ) {
        polygon('d', 14, 0, 9, 9, 5, 17, 7, 24, 15, 28, 24, 24, 26, 16, 23, 9, 20, 12, 18, 5)
        polygon('c', 14, 4, 10, 11, 7, 18, 9, 23, 15, 26, 22, 23, 24, 17, 22, 13, 19, 15, 17, 8)
        ellipse(15.5, 19.0, 6.5, 6.0, 'b')
        polygon('b', 14, 8, 11, 15, 18, 15)
        ellipse(15.5, 20.5, 4.8, 4.2, 'a')
        rect(12, 18, 2, 3, 'k')
        rect(18, 18, 2, 3, 'k')
        rect(15, 23, 2, 1, 'k')
        rect(4, 8, 2, 2, 'c')
        put(3, 13, 'b')
        rect(27, 6, 2, 2, 'c')
        put(28, 11, 'b')
        put(24, 3, 'b')
    },
    "minotaur" to MonsterArt(
        mapOf(
            'a' to 0xFFC88A5A, 'b' to 0xFF8A5432, 'c' to 0xFF50301C, 'y' to 0xFFE8C8A0, 'x' to 0xFF7A2A38,
            'X' to 0xFF481824, 'w' to 0xFFF4ECD8, 'm' to 0xFFD8DCE8, 'M' to 0xFF8088A0, 't' to 0xFF6A4A30,
            'g' to 0xFFF8D040, 'e' to 0xFFFF4030, 'k' to OUTLINE
        )
    ) {
        shaded(9, 23, 5, 7, 'b', 'b', 'c')
        shaded(18, 23, 5, 7, 'b', 'b', 'c')
        rect(9, 29, 5, 2, 'c')
        rect(18, 29, 5, 2, 'c')
        sphere(15.5, 18.0, 9.5, 7.0, 'a', 'b', 'c')
        line(12, 19, 19, 19, 'c')
        line(15, 15, 15, 20, 'c')
        shaded(9, 22, 14, 4, 'x', 'x', 'X')
        rect(15, 22, 2, 2, 'g')
        sphere(4.5, 18.5, 3.0, 5.5, 'a', 'b', 'c')
        line(28, 9, 28, 30, 't', 2)
        polygon('m', 28, 11, 23, 8, 22, 12, 23, 17, 28, 15)
        line(22, 9, 22, 16, 'M')
        sphere(26.5, 21.0, 3.0, 3.5, 'a', 'b', 'c')
        line(10, 5, 5, 5, 'w', 2)
        line(4, 5, 4, 1, 'w', 2)
        line(20, 5, 25, 5, 'w', 2)
        line(26, 5, 26, 1, 'w', 2)
        polygon('b', 10, 8, 6, 9, 10, 11)
        polygon('b', 21, 8, 25, 9, 21, 11)
        sphere(15.5, 8.0, 5.5, 5.0, 'a', 'b', 'c')
        sphere(15.5, 12.0, 4.0, 2.8, 'y', 'y', 'a')
        rect(12, 7, 2, 2, 'e')
        rect(18, 7, 2, 2, 'e')
        put(14, 11, 'k')
        put(17, 11, 'k')
        rect(14, 14, 4, 1, 'g')
        put(14, 13, 'g')
        put(17, 13, 'g')
    },
    "treant" to MonsterArt(
        mapOf(
            'a' to 0xFFB08858, 'b' to 0xFF7A5634, 'c' to 0xFF46301C, 'l' to 0xFF9CD05A, 'g' to 0xFF5A9238,
            'G' to 0xFF2E5A26, 'e' to 0xFFF8C040, 'k' to OUTLINE
        )
    ) {
        polygon('b', 11, 23, 4, 30, 12, 30)
        polygon('b', 20, 23, 27, 30, 19, 30)
        line(10, 17, 4, 14, 'b', 2)
        line(4, 14, 2, 9, 'b', 2)
        line(4, 15, 1, 18, 'b')
        line(21, 17, 26, 14, 'b', 2)
        line(26, 14, 28, 9, 'b', 2)
        line(27, 15, 30, 18, 'b')
        sphere(3.0, 8.0, 2.8, 2.6, 'l', 'g', 'G')
        sphere(28.5, 8.0, 2.8, 2.6, 'l', 'g', 'G')
        shaded(10, 10, 12, 19, 'a', 'b', 'c')
        line(13, 22, 13, 28, 'c')
        line(18, 23, 18, 28, 'c')
        put(11, 19, 'c')
        put(20, 18, 'c')
        sphere(9.0, 7.5, 5.5, 4.5, 'l', 'g', 'G')
        sphere(22.0, 7.5, 5.5, 4.5, 'l', 'g', 'G')
        sphere(15.5, 5.0, 7.0, 4.8, 'l', 'g', 'G')
        rect(12, 14, 2, 2, 'e')
        rect(18, 14, 2, 2, 'e')
        line(11, 12, 14, 13, 'c')
        line(20, 12, 17, 13, 'c')
        polygon('k', 13, 18, 18, 18, 17, 20, 14, 20)
        rect(15, 16, 2, 1, 'c')
    },
    "gargoyle" to MonsterArt(
        mapOf(
            'a' to 0xFFB4C4D8, 'b' to 0xFF7084A0, 'c' to 0xFF3E4C66, 'W' to 0xFF4C5C7A, 'e' to 0xFFFFA030,
            'w' to 0xFFF4F0E0, 'k' to OUTLINE
        )
    ) {
        polygon('W', 12, 13, 5, 3, 1, 8, 0, 20, 4, 17, 7, 22, 12, 20)
        line(5, 3, 1, 19, 'c')
        line(5, 3, 7, 21, 'c')
        line(5, 3, 12, 13, 'b', 2)
        put(5, 2, 'w')
        sphere(10.0, 25.5, 4.0, 4.0, 'a', 'b', 'c')
        rect(6, 29, 6, 2, 'c')
        put(6, 30, 'w')
        put(8, 30, 'w')
        put(10, 30, 'w')
        mirror()
        sphere(15.5, 20.0, 6.0, 6.5, 'a', 'b', 'c')
        line(10, 17, 13, 26, 'b', 2)
        line(20, 17, 17, 26, 'b', 2)
        line(10, 7, 8, 3, 'a', 2)
        line(20, 7, 22, 3, 'a', 2)
        sphere(15.5, 10.0, 5.5, 4.8, 'a', 'b', 'c')
        rect(12, 9, 2, 2, 'e')
        rect(18, 9, 2, 2, 'e')
        line(11, 7, 14, 8, 'c')
        line(20, 7, 17, 8, 'c')
        rect(13, 13, 6, 1, 'c')
        put(13, 14, 'w')
        put(18, 14, 'w')
        line(14, 18, 16, 20, 'c')
        line(16, 20, 15, 22, 'c')
    },
    "hydra" to MonsterArt(
        mapOf(
            'a' to 0xFFB8E078, 'b' to 0xFF5E9A48, 'c' to 0xFF2E5A34, 'x' to 0xFFECE0A0, 'X' to 0xFFB0A060,
            'r' to 0xFFD04050, 'w' to 0xFFF4F0E0, 'e' to 0xFFFF7030, 'k' to OUTLINE
        )
    ) {
        line(23, 28, 29, 28, 'b', 2)
        line(29, 28, 30, 22, 'c', 2)
        // The outer necks curl out from behind the body.
        line(9, 21, 4, 16, 'b', 4)
        line(4, 16, 4, 9, 'b', 3)
        line(4, 16, 4, 9, 'a')
        line(19, 21, 24, 16, 'b', 4)
        line(25, 16, 25, 9, 'b', 3)
        line(27, 18, 27, 9, 'c')
        sphere(15.5, 24.0, 10.0, 6.5, 'a', 'b', 'c')
        rect(6, 28, 5, 3, 'c')
        rect(21, 28, 5, 3, 'c')
        for (x in listOf(6, 8, 10, 21, 23, 25)) put(x, 30, 'w')
        shaded(12, 8, 8, 14, 'a', 'b', 'c')
        rect(14, 11, 4, 17, 'x')
        for (y in 12..27 step 2) rect(14, y, 4, 1, 'X')
        for ((x, y) in listOf(5 to 6, 26 to 6, 15 to 4)) {
            polygon('c', x - 3, y - 2, x - 4, y - 5, x - 1, y - 3)
            polygon('c', x + 4, y - 2, x + 5, y - 5, x + 2, y - 3)
            sphere(x + 0.5, y.toDouble(), 4.6, 3.6, 'a', 'b', 'c')
            rect(x - 2, y - 1, 2, 2, 'e')
            rect(x + 2, y - 1, 2, 2, 'e')
            put(x - 1, y, 'k')
            put(x + 2, y, 'k')
            rect(x - 1, y + 3, 4, 2, 'r')
            put(x - 1, y + 3, 'w')
            put(x + 2, y + 3, 'w')
        }
    },
    "demon" to MonsterArt(
        mapOf(
            'a' to 0xFF8A5A78, 'b' to 0xFF54304E, 'c' to 0xFF2C1830, 'W' to 0xFF3C1C34, 'f' to 0xFFFF7A2A,
            'y' to 0xFFFFE070, 'w' to 0xFFF4ECD8, 'g' to 0xFFB8A080, 'k' to OUTLINE
        )
    ) {
        polygon('W', 12, 13, 4, 3, 0, 9, 0, 23, 4, 19, 7, 24, 12, 21)
        line(4, 3, 1, 21, 'a')
        line(4, 3, 7, 22, 'a')
        shaded(9, 23, 5, 7, 'a', 'b', 'c')
        rect(8, 29, 6, 2, 'c')
        mirror()
        sphere(15.5, 18.0, 8.0, 7.0, 'a', 'b', 'c')
        sphere(7.0, 18.0, 2.8, 5.0, 'a', 'b', 'c')
        sphere(24.5, 18.0, 2.8, 5.0, 'a', 'b', 'c')
        line(15, 14, 13, 18, 'f')
        line(13, 18, 17, 20, 'f')
        line(17, 20, 15, 24, 'f')
        put(18, 16, 'f')
        put(11, 20, 'f')
        // A sword of fire.
        polygon('f', 27, 0, 25, 7, 26, 18, 29, 18, 31, 7)
        line(28, 4, 28, 17, 'y', 2)
        rect(24, 19, 7, 2, 'g')
        rect(27, 21, 2, 3, 'g')
        polygon('f', 11, 6, 12, 0, 14, 3, 16, 0, 18, 3, 20, 0, 21, 6)
        line(10, 7, 6, 6, 'w', 2)
        line(5, 6, 6, 1, 'w', 2)
        line(20, 7, 23, 6, 'w', 2)
        sphere(15.5, 9.0, 5.2, 5.0, 'a', 'b', 'c')
        rect(12, 8, 2, 2, 'y')
        rect(18, 8, 2, 2, 'y')
        line(11, 6, 14, 7, 'c')
        line(20, 6, 17, 7, 'c')
        rect(13, 12, 6, 1, 'f')
        put(13, 11, 'w')
        put(18, 11, 'w')
    },
    "frost-giant" to MonsterArt(
        mapOf(
            'a' to 0xFFC0E0F8, 'b' to 0xFF7AA8D8, 'c' to 0xFF44689C, 'w' to 0xFFFFFFFF, 's' to 0xFFD0D8E4,
            'S' to 0xFF8C98AC, 't' to 0xFF6A4A30, 'm' to 0xFFC8A050, 'M' to 0xFF84622C, 'i' to 0xFF9CF0FF,
            'I' to 0xFF4CB4DC, 'e' to 0xFF2040A0, 'k' to OUTLINE
        )
    ) {
        shaded(8, 25, 6, 6, 'b', 'c', 'c')
        shaded(18, 25, 6, 6, 'b', 'c', 'c')
        sphere(15.5, 19.0, 10.5, 8.0, 'a', 'b', 'c')
        shaded(7, 23, 18, 4, 's', 's', 'S')
        for (x in 7..24 step 2) put(x, 27, 's')
        line(8, 14, 20, 23, 't', 2)
        sphere(4.0, 19.0, 3.5, 6.0, 'a', 'b', 'c')
        rect(1, 21, 7, 2, 's')
        // A club of ice.
        line(28, 14, 28, 28, 't', 2)
        polygon('I', 25, 5, 28, 0, 31, 4, 31, 15, 27, 17)
        polygon('i', 26, 5, 28, 2, 28, 14, 27, 15)
        sphere(27.0, 21.0, 3.4, 3.2, 'a', 'b', 'c')
        sphere(15.5, 8.5, 6.0, 5.5, 'a', 'b', 'c')
        polygon('w', 9, 10, 22, 10, 20, 17, 16, 21, 11, 17)
        line(13, 13, 14, 18, 's')
        line(18, 13, 17, 18, 's')
        rect(14, 12, 4, 1, 'c')
        rect(11, 7, 3, 1, 'w')
        rect(18, 7, 3, 1, 'w')
        rect(12, 8, 2, 1, 'e')
        rect(18, 8, 2, 1, 'e')
        shaded(10, 2, 12, 4, 'm', 'm', 'M')
        rect(15, 2, 2, 5, 'M')
        line(9, 3, 6, 0, 'w', 2)
        line(21, 3, 23, 0, 'w', 2)
    }
)
