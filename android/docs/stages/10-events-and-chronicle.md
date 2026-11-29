# Stage 10. Events and chronicle

Status: rough · Depends on: stage 7, stage 9 · Sources: GAME_DESIGN 8.5, 8a.8, 16.1; RM 17a, RM 17b, RM 19 (chronicle)

## Goal
Every run tells a different story. A storyteller picks events from a weighted table, and a chronicle records what happened, so even a hands-off run reads like a history. This is the RimWorld idea from 16.1: the same world conditions must still produce different histories.

## Starts from
Stage 9: faith and panic counters, powers. Stage 7: seasons and weather.

## Scope
**In:**
- `events.json`: id, weight, conditions (known types only), strength, panic. Starting events that need no combat: bad harvest, drought, storm damage, fire in a hut, wanderers or refugees arrive (new people, strains food and housing, GAME_DESIGN 15.2), meteor shower, a traveller with a rumour.
- Storyteller v1: spaces calm and crisis (modes Peaceful, Normal, Harsh, Off). If it has been quiet too long it triggers something; after a crisis it gives a break.
- **Chronicle:** a ring buffer of notable entries (births and deaths of named people, buildings, disasters, first discoveries), a panel to scroll it, and filters. Milestones such as the first death or the first winter are highlighted.
- Event notifications on screen with a "go to" button for the camera.

**Out:** monsters and raids (Stages 15, 16), prophecies and legends, rumour counters between settlements, auto-camera (all backlog), chronicle export.

## Technical notes
- Event conditions and effects use the same validated type lists as the planner rules, so unknown types are rejected.
- Chronicle text is built from templates plus ids; entries are stored as ids and numbers, not strings, and formatted when shown.
- Determinism (OPEN_QUESTIONS 31): the storyteller has its own RNG stream.

## Done when
- Two seeds give clearly different chronicles over the same number of years.
- "Off" mode produces no events; "Harsh" visibly produces more crises.
- The chronicle never slows a frame and survives save and load.

## Open questions
1. Does the storyteller see the player's actions? -> yes: crises the player causes with powers do not count as storyteller events (matches 15.1 panic rules).

## Sources
GAME_DESIGN 8.5, 8a.8, 15.2, 16.1; RM 17a, 17b, 19.
