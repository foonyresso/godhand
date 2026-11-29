# Stage 16. Defence and raids

Status: rough · Depends on: stage 15, stage 14 · Sources: GAME_DESIGN 5.5, 7.4, 16.5, 16.8; RM 13, RM 16 (replaced by raids), RM 14 (heroes, late step); OPEN_QUESTIONS F (22-24)

## Goal
The settlement can defend itself, and the world sends trouble. Settlers grab weapons, hide, and fight; walls and towers matter. Raids arrive from the map edge on a storyteller schedule, so there are no simulated rival kingdoms (16.8).

## Starts from
Stage 15 monsters, health and loot; Stage 14 tech and stars; Stage 10 storyteller.

## Scope
**In:**
- **Militia:** in danger, civilians take weapons; people hide in houses. Barracks and a training yard produce soldiers.
- **First warrior line, three steps** (16.5): man with a club, spiked club with hide armour, knight with sword and plate. Ranged and magic lines are sketched only.
- **Walls, fence, gate and watchtower** as buildings with stars.
- **Raids:** storyteller sends groups from the map edge, strength scaled by settlement wealth and threat budget with recovery periods, so a passive settlement is never wiped out at once (OPEN_QUESTIONS 22). First raid types: raiders and a mutated animal pack.
- Abstract **hostile factions**: name, banner, tech level, attitude (16.8). Light diplomacy (pay off, ransom, truce) is optional and later in this stage or after.
- Alerts ("Attack!") and a defence indicator in the problem finder.
- **Heroes** (RM 14) are a late sub-step: an exceptional person with level, ability and an item (rules from 4.5); only if time allows.

**Out:** sieges and siege engines, cavalry, large armies, simulated neighbours, group simulation of far fights (added when settlements multiply in Stage 17).

## Technical notes
- Raids reuse monster AI and combat from Stage 15; raiders just have a goal ("go to the settlement") and a weapon set from the item system.
- Abstract factions are data plus one generator; no AI kingdoms on the map.
- Every fight needs a morale rule (flee when losing) so battles end.

## Done when
- A settlement with a wall and militia survives a raid that kills an unprepared one.
- The first raid cannot wipe out a settlement that only just started.
- Frame time stays in budget during a 100 vs 100 fight.

## Open questions
1. Can the player negotiate with raiders (OPEN_QUESTIONS 23)? -> yes, ransom and tribute, in a late step.
2. Do factions remember grudges (24)? -> a few persistent factions per world.

## Sources
GAME_DESIGN 5.5, 7.4, 16.5, 16.8; RM 13, 14, 16; OPEN_QUESTIONS 22-24.
