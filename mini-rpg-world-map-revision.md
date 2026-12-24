# Mini RPG: World Map Revision

2026-12-22. This replaces the 5×5 grid and free picking in the earlier Mini RPG documents. Combat, levels, boons, items and herbs are unchanged except where noted.

## The maps

The player picks a size when setting up the game. The game then picks one of the three maps of that size at random, and shows its name on the map.

| Size | Monsters | Turns each | Maps | Castle's distance from home |
|---|---|---|---|---|
| Small | 21 | 12 | The Old Kingdom, Frostfang Isle, The Mirewood | 4 or 5 roads |
| Medium | 29 | 15 | The Golden Sands, The Lakelands, The Broken Crown | 4 or 5 roads |
| Large (default) | 39 | 16 | The Wide Realm, Winter's Reach, The Wyrmlands | 5 or 6 roads |

- A map is an island of named places joined by roads: a home village at each end, the castle in the centre, and a monster everywhere else. The maps are in `RpgMaps`, and what a size means is in `MapSize`. A new map only needs adding to `RpgMaps`; the tests check that it is fair and draws properly.
- The land and the places never change. Each game rolls its own monsters and leaves out a few pairs of side roads.
- Roads and monster tiers are mirrored through the castle, so both heroes face an equal journey, and nowhere is a dead end.
- Monsters get tougher towards the castle, row by row (`MapSize.tierRows`). Each side has a tier 4 lair close to the castle, and large maps have two.
- A small map fits on the screen. The others are bigger: drag to look around. The view follows the player's hero, and an overview in the corner shows the whole island and jumps to wherever it is tapped.

## The monsters

- There are 24, six in each tier. Each game uses four of the six in a tier (`KINDS_PER_TIER`) and deals them out evenly, so games differ and no single monster fills a map.
- Two abilities are new. The Scorpion's sting ignores Defense. The Treant and the Hydra hurt whoever hits them.
- A Wyrm, Lich, Hydra, Demon or Frost Giant holds the castle, with more HP and Attack than one in a lair: +12 HP on small maps, +26 HP and +2 Attack on medium ones, +40 HP and +4 Attack on large ones.

## A turn

Walk one road to a neighbouring place (`HuntTurn.placeId`). Turns still go A, B, B, A, for 12, 15 or 16 turns each depending on the map's size. The highest level is 14, up from 9, so the extra fights keep paying off.

| At the other end | What happens |
|---|---|
| Monster, and you win | You move in. XP, loot and herbs as before. The place is now safe for both heroes. |
| Monster, and you lose | You stay where you were with half your HP. The monster stays, at full strength. |
| Village or cleared place | You move there and rest, restoring all HP. |

Heroes can share a place. They only fight each other in the final battle.

## The castle and the final battle

- The guardian's wounds last, unlike other monsters'. A failed attack weakens it for the next hero to try, whoever that is.
- Beating the castle's guardian ends the hunt at once. The hero who did it is healed and has +2 Defense in the final battle. The rival fights with whatever HP they have.
- If nobody takes the castle before the turns run out, the final battle starts without the bonus.
- Undecided boons take the first one offered. Undecided loot is now worn if its tier is higher than what the hero has, and otherwise sold. Before, it was always sold, which would have wasted the guardian's drop.

## Balance

900 games between two bots for each size, on 2026-12-24:

| Measure | Small | Medium | Large |
|---|---|---|---|
| Castle taken in time | 73% | 75% | 74% |
| Between maps of that size | 71–75% | 73–77% | 70–78% |
| Attacks on the castle that failed | 44% | 44% | 46% |
| Castle holder won the final battle | 95% | 92% | 87% |
| First player won | 49% | 49% | 47% |
| Average final level (of 14) | 8 | 11 | 13 |

The holder wins often because the bots only take the castle once they expect to win the battle it starts. `RpgPracticeTest` plays 200 games of each size and fails if these figures drift too far.

The Broken Crown first had no way from its western ring to the castle's gates, and the castle fell in only 55% of games. One more road there fixed it.

Earlier findings, from the first version of the map (23 places, 24 turns):

- An Ogre Lord as guardian kept the castle in 47 of 71 games, so it was dropped.
- A tougher guardian without lasting wounds did not make the castle a dilemma, because heroes just avoided it: at +6 HP and +2 Attack it was taken in 37% of 300 games. Lasting wounds fixed that.

On bigger maps heroes arrive stronger, so the +12 HP that worked on the small one lost only 18% of attacks on the large one. That is why the guardian gets tougher with the map's size.

Levers: `guardianHp`, `guardianAttack` and `turns` in `MapSize`; `CASTLE_DEFENSE`, `KINDS_PER_TIER` and `castleGuardians` in `RpgContent`.

## Compatibility

`engineVersion` is 2. Games started on the old grid, or on the world map before there were sizes, still load, but the server rejects their moves and the app asks the player to resign. The app and server have to be released together.
