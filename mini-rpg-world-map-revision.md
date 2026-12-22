# Mini RPG: World Map Revision

2026-12-22. This replaces the 5×5 grid and free picking in the earlier Mini RPG documents. Combat, levels, boons, items and herbs are unchanged except where noted.

## The world

- 23 named places joined by roads: a home village at the south and north ends, the castle in the centre, and 20 places with a monster.
- The land, the places and their positions are the same in every game (`RpgWorld`). Each game rolls its own monsters and leaves out three pairs of side roads.
- Roads and monster tiers are mirrored through the castle, so both heroes face an equal journey. The castle is 4 or 5 roads from home, and nowhere is a dead end.
- Tier 1 surrounds the villages, mostly tier 2 is further out, and tier 3 is near the walls. One of the three pairs of places near the walls is a tier 4 lair.
- A Wyrm or a Lich holds the castle, with 12 more HP than one in a lair.

## A turn

Walk one road to a neighbouring place (`HuntTurn.placeId`). Turns still go A, B, B, A, for at most 12 each.

| At the other end | What happens |
|---|---|
| Monster, and you win | You move in. XP, loot and herbs as before. The place is now safe for both heroes. |
| Monster, and you lose | You stay where you were with half your HP. The monster stays, at full strength. |
| Village or cleared place | You move there and rest, restoring all HP. |

Heroes can share a place. They only fight each other in the final battle.

## The castle and the final battle

- The guardian's wounds last, unlike other monsters'. A failed attack weakens it for the next hero to try, whoever that is.
- Beating the castle's guardian ends the hunt at once. The hero who did it is healed and has +2 Defense in the final battle. The rival fights with whatever HP they have.
- If nobody takes the castle in 24 turns, the final battle starts without the bonus.
- Undecided boons take the first one offered. Undecided loot is now worn if its tier is higher than what the hero has, and otherwise sold. Before, it was always sold, which would have wasted the guardian's drop.

## Balance

`RpgPracticeTest.botGamesAreARaceForTheCastle` plays 200 games between two bots. On 2026-12-22:

| Measure | Result |
|---|---|
| Attacks on the castle that failed | 115 of 274 |
| Castle taken in time | 159 of 200 games |
| Castle holder won the final battle | 143 of those 159 |
| First player won | 100 of 200 |
| Average length | 20 of 24 turns |
| Average final level | 8 of 9 |

The holder wins often because the bots only take the castle once they expect to win the battle it starts. An Ogre Lord as guardian was dropped: it kept the castle in 47 of 71 games.

A tougher guardian without lasting wounds was tried first. It did not make the castle a dilemma, because heroes just avoided it: at +6 HP and +2 Attack it was taken in 37% of 300 games. With lasting wounds and +12 HP it was taken in 78% of 300 games, the first attack failed in 73% of the games that had one, and 19% of captures came after the rival had failed.

Levers: `GUARDIAN_HP`, `CASTLE_DEFENSE`, `TOTAL_PICKS`, `castleGuardians` in `RpgContent`.

## Compatibility

`engineVersion` is 2. Games started on the old grid still load, but the server rejects their moves and the app asks the player to resign. The app and server have to be released together.
