package com.greenopal.quickgames.games.rpg

/**
 * Every map there is, three of each size. A game picks one of its size at random. New ones only
 * need adding here: the tests check that they are fair and that no road runs into another place.
 */
object RpgMaps {
    val all: List<RpgMap> = listOf(
        RpgMap(
            "kingdom", "The Old Kingdom", MapSize.SMALL,
            south = listOf(
                Site("South Haven", Biome.TOWN, 120, 220), Site("Miller's Field", Biome.PLAINS, 62, 204),
                Site("Whisper Wood", Biome.FOREST, 120, 188), Site("Fox Hills", Biome.HILLS, 178, 204),
                Site("Murk Fen", Biome.SWAMP, 24, 172), Site("Thornwood", Biome.FOREST, 82, 164),
                Site("Barrow Downs", Biome.PLAINS, 158, 164), Site("Dune Sea", Biome.DESERT, 216, 172),
                Site("South Gate", Biome.RUINS, 120, 157), Site("West Gate", Biome.RUINS, 70, 126),
                Site("Wyrm Peaks", Biome.MOUNTAINS, 24, 126)
            ),
            north = listOf(
                "Giant's Teeth" to Biome.MOUNTAINS, "East Gate" to Biome.RUINS, "North Gate" to Biome.RUINS,
                "Frost Moor" to Biome.HILLS, "Raven Wood" to Biome.FOREST, "Old Orchard" to Biome.PLAINS,
                "Salt Marsh" to Biome.SWAMP, "Stony Rise" to Biome.HILLS, "Elder Grove" to Biome.FOREST,
                "Windy Meadow" to Biome.PLAINS, "North Watch" to Biome.TOWN
            ),
            roads = "0-1 0-2 0-3 1-4 3-7 4-10 10-15 8-11 9-11 1-5 2-5 2-6 3-6 4-9 5-8 6-8 " +
                "5-9 9-10 9-15 9-16",
            river = listOf(96 to 138, 84 to 146, 60 to 149, 42 to 146, 22 to 150, 0 to 148)
        ),
        RpgMap(
            "frostfang", "Frostfang Isle", MapSize.SMALL,
            south = listOf(
                Site("Frostholm", Biome.TOWN, 58, 202), Site("Glacier Edge", Biome.SNOW, 40, 169),
                Site("Silent Snow", Biome.SNOW, 74, 172), Site("Tangle Wood", Biome.FOREST, 105, 196),
                Site("Blizzard Pass", Biome.SNOW, 199, 191), Site("Iron Mine", Biome.MOUNTAINS, 21, 137),
                Site("Avalanche Slope", Biome.SNOW, 32, 95), Site("Stag Wood", Biome.FOREST, 155, 193),
                Site("Snowy Pines", Biome.SNOW, 68, 78), Site("Crumbling Wall", Biome.RUINS, 73, 128),
                Site("Broken Tower", Biome.RUINS, 132, 167)
            ),
            north = listOf(
                "Sunken Temple" to Biome.RUINS, "Shattered Arch" to Biome.RUINS, "Lonely Igloo" to Biome.SNOW,
                "Hollow Oak" to Biome.FOREST, "Pale Woods" to Biome.SNOW, "Deep Delve" to Biome.MOUNTAINS,
                "Spider Nest" to Biome.FOREST, "Cold Harbour" to Biome.SNOW, "Crystal Cavern" to Biome.SNOW,
                "Wyrm Peaks" to Biome.MOUNTAINS, "Icewatch" to Biome.TOWN
            ),
            roads = "0-1 0-2 0-3 1-2 1-5 2-3 3-7 4-7 4-14 4-16 5-6 5-9 6-9 7-10 8-9 8-12 " +
                "9-11 10-11",
            river = listOf(148 to 132, 168 to 140, 184 to 132, 204 to 124, 224 to 128, 240 to 124)
        ),
        RpgMap(
            "mirewood", "The Mirewood", MapSize.SMALL,
            south = listOf(
                Site("Reedham", Biome.TOWN, 149, 211), Site("Lantern Fen", Biome.SWAMP, 94, 200),
                Site("Leech Pool", Biome.SWAMP, 126, 171), Site("Hunter's Glade", Biome.FOREST, 181, 182),
                Site("Drowned Village", Biome.SWAMP, 20, 157), Site("Green Chapel", Biome.FOREST, 58, 191),
                Site("Murk Fen", Biome.SWAMP, 197, 152), Site("Black Bog", Biome.SWAMP, 209, 120),
                Site("Toad Hollow", Biome.SWAMP, 58, 156), Site("Crumbling Wall", Biome.RUINS, 167, 134),
                Site("King's Tomb", Biome.RUINS, 91, 165)
            ),
            north = listOf(
                "Broken Tower" to Biome.RUINS, "Lost Library" to Biome.RUINS, "Spider Nest" to Biome.FOREST,
                "Sunken Road" to Biome.SWAMP, "Haywain" to Biome.PLAINS, "Mist Fen" to Biome.SWAMP,
                "Witch's Hollow" to Biome.FOREST, "Willow Bog" to Biome.SWAMP, "Bramble Dell" to Biome.FOREST,
                "Hollow Oak" to Biome.FOREST, "Fenwick" to Biome.TOWN
            ),
            roads = "0-1 0-2 0-3 1-2 1-5 2-3 3-6 4-5 4-8 4-15 5-10 6-7 6-9 7-9 7-14 8-10 " +
                "9-11 10-11",
            river = listOf(100 to 100, 84 to 80, 84 to 60, 104 to 56, 120 to 36, 132 to 16, 132 to 0),
            lakes = listOf(Lake(33, 63, 9, 8), Lake(60, 129, 9, 8))
        ),
        RpgMap(
            "sands", "The Golden Sands", MapSize.MEDIUM,
            south = listOf(
                Site("Palmhaven", Biome.TOWN, 160, 288), Site("Salt Pan", Biome.DESERT, 112, 271),
                Site("Beggar's Common", Biome.PLAINS, 145, 248), Site("Scorpion Flats", Biome.DESERT, 203, 239),
                Site("Lost Oasis", Biome.DESERT, 74, 258), Site("Glass Dunes", Biome.DESERT, 24, 220),
                Site("Bone Desert", Biome.DESERT, 275, 244), Site("Burning Sands", Biome.DESERT, 231, 268),
                Site("Dry Well", Biome.DESERT, 102, 209), Site("Wyrm Peaks", Biome.MOUNTAINS, 267, 204),
                Site("Buried City", Biome.DESERT, 58, 193), Site("Sun Temple", Biome.DESERT, 37, 158),
                Site("Vulture Rock", Biome.DESERT, 220, 202), Site("Forgotten Well", Biome.RUINS, 180, 206),
                Site("Standing Stones", Biome.RUINS, 106, 168)
            ),
            north = listOf(
                "Lost Library" to Biome.RUINS, "Crumbling Wall" to Biome.RUINS, "Old Barracks" to Biome.RUINS,
                "Dragon's Spine" to Biome.MOUNTAINS, "Serpent Dunes" to Biome.DESERT, "Sunken Temple" to Biome.RUINS,
                "Red Canyon" to Biome.DESERT, "Fox Hills" to Biome.HILLS, "Goblin Camp" to Biome.HILLS,
                "Dune Sea" to Biome.DESERT, "Camel Track" to Biome.DESERT, "Toppled Keep" to Biome.RUINS,
                "Horse Plain" to Biome.PLAINS, "Mirage Pool" to Biome.DESERT, "Sunwell" to Biome.TOWN
            ),
            roads = "0-1 0-2 0-3 1-2 1-4 1-8 2-3 2-8 3-7 4-5 4-8 4-10 5-10 5-11 6-7 6-9 " +
                "6-12 7-12 9-12 9-19 10-11 11-14 12-13 13-15 13-16 14-15",
            river = listOf(168 to 132, 168 to 112, 156 to 92, 148 to 72, 136 to 52, 128 to 32, 128 to 12, 124 to 0)
        ),
        RpgMap(
            "lakelands", "The Lakelands", MapSize.MEDIUM,
            south = listOf(
                Site("Lakeside", Biome.TOWN, 77, 275), Site("Long Acre", Biome.PLAINS, 41, 221),
                Site("Windy Meadow", Biome.PLAINS, 82, 230), Site("Shadow Grove", Biome.FOREST, 130, 266),
                Site("Willow Bog", Biome.SWAMP, 22, 99), Site("Hunter's Glade", Biome.FOREST, 220, 281),
                Site("Heather Moor", Biome.HILLS, 245, 248), Site("Beggar's Common", Biome.PLAINS, 45, 181),
                Site("Stag Wood", Biome.FOREST, 60, 114), Site("Witch's Hollow", Biome.FOREST, 170, 256),
                Site("Gallows Green", Biome.PLAINS, 74, 153), Site("Raven Wood", Biome.FOREST, 121, 215),
                Site("Mossy Dell", Biome.FOREST, 106, 119), Site("Fallen Gate", Biome.RUINS, 107, 176),
                Site("Standing Stones", Biome.RUINS, 174, 214)
            ),
            north = listOf(
                "Shattered Arch" to Biome.RUINS, "Broken Tower" to Biome.RUINS, "Goblin Camp" to Biome.HILLS,
                "Bandit Hollow" to Biome.HILLS, "Drowned Village" to Biome.SWAMP, "Stony Rise" to Biome.HILLS,
                "Fox Hills" to Biome.HILLS, "Hollow Oak" to Biome.FOREST, "Elder Grove" to Biome.FOREST,
                "Beacon Hill" to Biome.HILLS, "Badger Down" to Biome.HILLS, "Sleeping Giant" to Biome.HILLS,
                "Spider Nest" to Biome.FOREST, "Whisper Wood" to Biome.FOREST, "Ferrytown" to Biome.TOWN
            ),
            roads = "0-1 0-2 0-3 1-2 1-7 2-3 2-7 2-11 3-9 3-11 4-8 4-24 5-6 5-9 6-18 6-22 " +
                "7-10 7-13 8-10 9-14 10-12 10-13 11-14 12-16 13-15 14-15",
            river = listOf(148 to 188, 148 to 208, 144 to 228, 132 to 244, 112 to 252, 104 to 272, 104 to 292, 96 to 312, 96 to 320),
            lakes = listOf(Lake(207, 240, 22, 17), Lake(282, 177, 19, 16), Lake(78, 195, 15, 12))
        ),
        RpgMap(
            "crown", "The Broken Crown", MapSize.MEDIUM,
            south = listOf(
                Site("Stonebridge", Biome.TOWN, 230, 282), Site("Stony Rise", Biome.HILLS, 185, 278),
                Site("Heather Moor", Biome.HILLS, 209, 245), Site("High Shrine", Biome.MOUNTAINS, 258, 242),
                Site("Moat House", Biome.RUINS, 296, 146), Site("Troll Pass", Biome.MOUNTAINS, 62, 258),
                Site("Iron Mine", Biome.MOUNTAINS, 257, 107), Site("Silver Mine", Biome.MOUNTAINS, 275, 201),
                Site("Shattered Arch", Biome.RUINS, 254, 160), Site("Mossy Dell", Biome.FOREST, 107, 260),
                Site("Whisper Wood", Biome.FOREST, 146, 269), Site("Stag Wood", Biome.FOREST, 105, 216),
                Site("Dwarf Door", Biome.MOUNTAINS, 213, 204), Site("Hall of Echoes", Biome.RUINS, 210, 158),
                Site("Fallen Gate", Biome.RUINS, 151, 208)
            ),
            north = listOf(
                "Silent Chapel" to Biome.RUINS, "Ruined Abbey" to Biome.RUINS, "Eagle's Nest" to Biome.MOUNTAINS,
                "Old Orchard" to Biome.PLAINS, "Windy Meadow" to Biome.PLAINS, "Miller's Field" to Biome.PLAINS,
                "Grey Moor" to Biome.HILLS, "Cinder Peak" to Biome.MOUNTAINS, "Cloud Ledge" to Biome.MOUNTAINS,
                "Deep Delve" to Biome.MOUNTAINS, "Frost Moor" to Biome.HILLS, "Storm Crag" to Biome.MOUNTAINS,
                "Sleeping Giant" to Biome.HILLS, "Beacon Hill" to Biome.HILLS, "Highcliff" to Biome.TOWN
            ),
            roads = "0-1 0-2 0-3 1-2 1-10 2-3 2-10 3-7 3-12 4-6 4-7 4-8 5-9 5-11 5-24 6-8 " +
                "6-19 7-8 7-12 9-10 9-11 10-14 11-14 12-13 13-15 13-16 14-15",
            river = listOf(136 to 176, 116 to 192, 96 to 192, 76 to 188, 56 to 192, 36 to 200, 16 to 208, 0 to 212)
        ),
        RpgMap(
            "realm", "The Wide Realm", MapSize.LARGE,
            south = listOf(
                Site("South Haven", Biome.TOWN, 200, 372), Site("Miller's Field", Biome.PLAINS, 120, 352),
                Site("Whisper Wood", Biome.FOREST, 200, 326), Site("Fox Hills", Biome.HILLS, 280, 352),
                Site("Murk Fen", Biome.SWAMP, 54, 324), Site("Thornwood", Biome.FOREST, 108, 302),
                Site("Shepherd's Rest", Biome.PLAINS, 162, 292), Site("Barrow Downs", Biome.PLAINS, 238, 292),
                Site("Red Canyon", Biome.DESERT, 292, 302), Site("Dune Sea", Biome.DESERT, 346, 324),
                Site("Drowned Village", Biome.SWAMP, 32, 268), Site("Witch's Hollow", Biome.FOREST, 84, 252),
                Site("Old Battlefield", Biome.RUINS, 140, 254), Site("Broken Tower", Biome.RUINS, 260, 254),
                Site("Bone Desert", Biome.DESERT, 316, 252), Site("Lost Oasis", Biome.DESERT, 368, 268),
                Site("South Gate", Biome.RUINS, 200, 250), Site("West Gate", Biome.RUINS, 142, 204),
                Site("Troll Pass", Biome.MOUNTAINS, 88, 202), Site("Wyrm Peaks", Biome.MOUNTAINS, 34, 204)
            ),
            north = listOf(
                "Giant's Teeth" to Biome.MOUNTAINS, "Eagle's Nest" to Biome.MOUNTAINS, "East Gate" to Biome.RUINS,
                "North Gate" to Biome.RUINS, "Frost Moor" to Biome.HILLS, "Goblin Camp" to Biome.HILLS,
                "Sunken Temple" to Biome.RUINS, "Standing Stones" to Biome.RUINS, "Spider Nest" to Biome.FOREST,
                "Salt Marsh" to Biome.SWAMP, "Stony Rise" to Biome.HILLS, "Raven Wood" to Biome.FOREST,
                "Old Orchard" to Biome.PLAINS, "Crow's Field" to Biome.PLAINS, "Shadow Grove" to Biome.FOREST,
                "Reed Marsh" to Biome.SWAMP, "Elder Grove" to Biome.FOREST, "Windy Meadow" to Biome.PLAINS,
                "Bramble Hill" to Biome.HILLS, "North Watch" to Biome.TOWN
            ),
            roads = "0-1 0-2 0-3 1-4 3-9 4-10 9-15 10-19 19-25 16-20 17-20 1-5 2-6 2-7 3-8 4-5 " +
                "5-6 6-7 7-8 8-9 5-11 5-12 6-12 7-13 8-13 8-14 10-11 11-12 13-14 14-15 11-18 12-16 " +
                "13-16 12-17 17-18 18-19 18-26 17-27",
            river = listOf(178 to 219, 164 to 227, 140 to 229, 112 to 226, 84 to 229, 58 to 235, 30 to 236, 0 to 233)
        ),
        RpgMap(
            "winter", "Winter's Reach", MapSize.LARGE,
            south = listOf(
                Site("Emberford", Biome.TOWN, 88, 348), Site("Barrow Downs", Biome.PLAINS, 49, 326),
                Site("Shadow Grove", Biome.FOREST, 81, 270), Site("King's Pasture", Biome.PLAINS, 127, 327),
                Site("Hollow Oak", Biome.FOREST, 185, 353), Site("Lonely Igloo", Biome.SNOW, 35, 98),
                Site("Raven Wood", Biome.FOREST, 251, 360), Site("Bramble Dell", Biome.FOREST, 166, 306),
                Site("Sleeping Giant", Biome.HILLS, 293, 336), Site("Badger Down", Biome.HILLS, 48, 146),
                Site("Stag Wood", Biome.FOREST, 64, 230), Site("Owl Wood", Biome.FOREST, 225, 299),
                Site("White Waste", Biome.SNOW, 94, 109), Site("Thornwood", Biome.FOREST, 124, 264),
                Site("Heather Moor", Biome.HILLS, 71, 185), Site("Frostbite Hollow", Biome.SNOW, 138, 124),
                Site("Ice Caves", Biome.SNOW, 115, 187), Site("Silent Snow", Biome.SNOW, 154, 168),
                Site("Sunken Temple", Biome.RUINS, 195, 144), Site("Ruined Abbey", Biome.RUINS, 149, 223)
            ),
            north = listOf(
                "Broken Tower" to Biome.RUINS, "Hall of Echoes" to Biome.RUINS, "Shattered Arch" to Biome.RUINS,
                "Crumbling Wall" to Biome.RUINS, "Silent Chapel" to Biome.RUINS, "Crow's Field" to Biome.PLAINS,
                "Deep Delve" to Biome.MOUNTAINS, "Goblin Camp" to Biome.HILLS, "Mammoth Track" to Biome.SNOW,
                "Eagle's Nest" to Biome.MOUNTAINS, "Old Orchard" to Biome.PLAINS, "Cold Harbour" to Biome.SNOW,
                "Blizzard Pass" to Biome.SNOW, "Winter Shrine" to Biome.SNOW, "Frost Moor" to Biome.HILLS,
                "Frozen Lake" to Biome.SNOW, "Glacier Edge" to Biome.SNOW, "Storm Crag" to Biome.MOUNTAINS,
                "Ice Fall" to Biome.SNOW, "Snowmelt" to Biome.TOWN
            ),
            roads = "0-1 0-2 0-3 1-2 2-3 2-10 2-13 3-4 3-7 4-6 4-7 4-11 5-9 5-12 5-32 6-8 " +
                "6-11 7-11 7-13 8-25 8-28 9-12 9-14 10-13 10-14 12-14 12-15 14-16 15-17 16-17 16-19 17-18 " +
                "17-19 18-20 18-21 19-20",
            river = listOf(212 to 172, 224 to 152, 220 to 132, 208 to 112, 208 to 92, 192 to 72, 184 to 52, 184 to 32, 164 to 20,
                148 to 8, 128 to 4, 124 to 0),
            lakes = listOf(Lake(294, 174, 23, 18))
        ),
        RpgMap(
            "wyrmlands", "The Wyrmlands", MapSize.LARGE,
            south = listOf(
                Site("Ashford", Biome.TOWN, 272, 364), Site("Heron Marsh", Biome.SWAMP, 214, 350),
                Site("Beggar's Common", Biome.PLAINS, 251, 324), Site("Poppy Field", Biome.PLAINS, 288, 300),
                Site("Drowned Village", Biome.SWAMP, 33, 289), Site("Rotting Pier", Biome.SWAMP, 58, 325),
                Site("Bone Desert", Biome.DESERT, 330, 310), Site("Toad Hollow", Biome.SWAMP, 110, 343),
                Site("Buried City", Biome.DESERT, 364, 203), Site("Sunken Road", Biome.SWAMP, 169, 340),
                Site("Leech Pool", Biome.SWAMP, 71, 267), Site("Mirage Pool", Biome.DESERT, 343, 241),
                Site("Toppled Keep", Biome.RUINS, 101, 300), Site("Forgotten Well", Biome.RUINS, 146, 301),
                Site("Scorpion Flats", Biome.DESERT, 299, 237), Site("Amber Mesa", Biome.DESERT, 304, 194),
                Site("Willow Bog", Biome.SWAMP, 212, 286), Site("Silent Chapel", Biome.RUINS, 140, 256),
                Site("Standing Stones", Biome.RUINS, 254, 224), Site("Sunken Temple", Biome.RUINS, 183, 253)
            ),
            north = listOf(
                "King's Tomb" to Biome.RUINS, "Moat House" to Biome.RUINS, "Old Battlefield" to Biome.RUINS,
                "Grey Moor" to Biome.HILLS, "Thunder Peak" to Biome.MOUNTAINS, "Deep Delve" to Biome.MOUNTAINS,
                "Raven Wood" to Biome.FOREST, "Shadow Grove" to Biome.FOREST, "Wyrm Peaks" to Biome.MOUNTAINS,
                "Dwarf Door" to Biome.MOUNTAINS, "Tangle Wood" to Biome.FOREST, "Iron Mine" to Biome.MOUNTAINS,
                "Hunter's Glade" to Biome.FOREST, "Dragon's Spine" to Biome.MOUNTAINS, "Griffin Rock" to Biome.MOUNTAINS,
                "Eagle's Nest" to Biome.MOUNTAINS, "Cloud Ledge" to Biome.MOUNTAINS, "Giant's Steps" to Biome.HILLS,
                "Heather Moor" to Biome.HILLS, "Wyrmwatch" to Biome.TOWN
            ),
            roads = "0-1 0-2 0-3 1-2 1-9 2-3 3-6 3-14 4-5 4-10 5-7 5-10 5-12 6-11 6-14 7-9 " +
                "7-12 7-13 8-11 8-15 8-30 9-13 9-16 10-12 11-14 11-15 12-17 13-16 14-15 15-18 16-19 17-19 " +
                "17-22 18-19 18-20 19-20",
            river = listOf(172 to 204, 152 to 208, 132 to 216, 116 to 232, 96 to 240, 76 to 240, 56 to 244, 36 to 252, 24 to 268,
                4 to 280, 0 to 280),
            lakes = listOf(Lake(255, 270, 28, 22), Lake(309, 345, 22, 18))
        )
    )

    val byId: Map<String, RpgMap> = all.associateBy { it.id }

    fun ofSize(size: MapSize): List<RpgMap> = all.filter { it.size == size }
}
