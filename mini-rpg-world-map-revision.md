# Mini RPG: World Map Revision

2026-12-22. This replaces the 5×5 grid and free picking in the earlier Mini RPG documents. Combat, levels, boons, items and herbs are unchanged except where noted.

## The world

- 41 named places joined by roads: a home village at the south and north ends, the castle in the centre, and 38 places with a monster.
- The land, the places and their positions are the same in every game (`RpgWorld`). Each game rolls its own monsters and leaves out up to six pairs of side roads.
- Roads and monster tiers are mirrored through the castle, so both heroes face an equal journey. The castle is 5 or 6 roads from home, and nowhere is a dead end.
- Tier 1 surrounds the villages, then comes a row of tiers 1 and 2, then a row of tiers 2 and 3. Of the castle's two pairs of gates, one is tier 3 and the other is a tier 4 lair. The flanks beyond them are split the same way.
- A Wyrm or a Lich holds the castle, with 40 more HP and 4 more Attack than one in a lair.
- The world is bigger than the screen. Drag to look around. The view follows the player's hero, and an overview in the corner shows the whole island and jumps to wherever it is tapped.

## A turn

Walk one road to a neighbouring place (`HuntTurn.placeId`). Turns still go A, B, B, A, for at most 16 each. The highest level is 14, up from 9, so the extra fights keep paying off.

| At the other end | What happens |
|---|---|
| Monster, and you win | You move in. XP, loot and herbs as before. The place is now safe for both heroes. |
| Monster, and you lose | You stay where you were with half your HP. The monster stays, at full strength. |
| Village or cleared place | You move there and rest, restoring all HP. |

Heroes can share a place. They only fight each other in the final battle.

## The castle and the final battle

- The guardian's wounds last, unlike other monsters'. A failed attack weakens it for the next hero to try, whoever that is.
- Beating the castle's guardian ends the hunt at once. The hero who did it is healed and has +2 Defense in the final battle. The rival fights with whatever HP they have.
- If nobody takes the castle in 32 turns, the final battle starts without the bonus.
- Undecided boons take the first one offered. Undecided loot is now worn if its tier is higher than what the hero has, and otherwise sold. Before, it was always sold, which would have wasted the guardian's drop.

## Balance

`RpgPracticeTest.botGamesAreARaceForTheCastle` plays 200 games between two bots. On 2026-12-22:

| Measure | Result |
|---|---|
| Attacks on the castle that failed | 121 of 270 |
| Castle taken in time | 149 of 200 games |
| Castle holder won the final battle | 131 of those 149 |
| First player won | 100 of 200 |
| Average length | 29 of 32 turns |
| Average final level | 13 of 14 |

The holder wins often because the bots only take the castle once they expect to win the battle it starts.

Earlier findings, from the first version of the map (23 places, 24 turns):

- An Ogre Lord as guardian kept the castle in 47 of 71 games, so it was dropped.
- A tougher guardian without lasting wounds did not make the castle a dilemma, because heroes just avoided it: at +6 HP and +2 Attack it was taken in 37% of 300 games. Lasting wounds fixed that.

On the bigger map heroes arrive stronger, so the +12 HP that worked on the small one lost only 18% of attacks. That is why the guardian is now much tougher.

Levers: `GUARDIAN_HP`, `GUARDIAN_ATTACK`, `CASTLE_DEFENSE`, `TOTAL_PICKS`, `castleGuardians` in `RpgContent`.

## Compatibility

`engineVersion` is 2. Games started on the old grid still load, but the server rejects their moves and the app asks the player to resign. The app and server have to be released together.
