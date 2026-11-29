# Stage 15. Monsters and loot

Status: rough · Depends on: stage 10, stage 13 · Sources: GAME_DESIGN 7.1-7.3, 7.6, 15.1, 16.7; RM 12; the existing arena (`World.kt`)

## Goal
The planet becomes dangerous. Wild monsters live around lairs, wander, hunt, and attack people and buildings. They drop loot, and loot opens new crafting. The arena combat engine finally moves onto the real map.

## Starts from
Stage 10 events, Stage 13 items and crafting. The arena (`ArenaScreen`) is still the test bed for combat numbers.

## Scope
**In:**
- First monster types: beasts (wolf, boar, snake), possibly goblin camps next. Stats from the six-stat model (HP, mana, two attacks, two defences) for monsters and soldiers; civilians use HP and stamina only (15.1).
- **Lairs** on the map: a lair spawns monsters on a timer, level 1-5 with growth; monsters patrol, hunt, return home, and may gather into a pack.
- Combat logic ported from `World.kt` (grid search for targets, projectiles, sparks) onto the tile map with path blocking; the arena keeps working and is used to tune balance.
- **Health and injury:** people can be hurt, flee or die; a healer job and bandages (light).
- **Loot** drops from monsters (hide, bone, gems) and feeds Stage 13 recipes; loot unlocks a few new buildings (16.7).
- Notifications "lair attacks", and lair markers visible on the map.

**Out:** undead, insects, elementals, ancient bosses and world bosses (later rings, 7.6); heroes (Stage 16 or backlog); spreading disease; magic monsters (Stage 18).

## Technical notes
- The target-search grid in `World.kt` is a fixed 67 x 42 over 3200 x 2000 units; the ported version derives its size from the map.
- Monsters share the SoA style and bucketed AI of Stage 11; far lairs tick as counters, not as individuals.
- Meteor and other powers now hurt people; power prices from Stage 9 are rechecked.

## Done when
- A lair on the map sends wolves; unprepared settlers lose people, careful ones survive.
- Loot appears in storage and unlocks at least one new recipe or building.
- Arena and map combat stay within the same frame budget.

## Open questions
1. Where do monsters come from in the story (OPEN_QUESTIONS 4)? -> native fauna plus magic mutation after Stage 18.

## Sources
GAME_DESIGN 7.1-7.3, 7.6, 15.1, 16.7; RM 12; `android/app/src/main/java/com/godhand/android/World.kt`.
