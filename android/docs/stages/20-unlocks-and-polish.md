# Stage 20. Unlocks and polish

Status: rough · Depends on: stage 19 · Sources: GAME_DESIGN 14, 15.4, 16.9, 16.10; RM 18b, RM 19, RM 19b, RM 20, RM 20b

## Goal
The game gets its long-term hooks and a finishing pass. A meta profile remembers achievements across runs and unlocks different (not stronger) content. The whole game is profiled, balanced and made comfortable on real phones. This stage will be split into smaller ones when we reach it.

## Starts from
Stage 19: a complete run from crash to launch.

## Scope
**In:**
- **Achievements and unlocks** (RM 19b, 16.9): a profile file separate from world saves; example triggers: 0 % or 100 % faith, 100 000 population, found an artifact; unlocks are secret tech nodes, buildings and unique units with different traits. An option to play "pure" without unlocks.
- **Save migration** between app versions (RM 19), minimap, chronicle export, settings.
- **LOD finalisation** (RM 18b): Large and Huge maps (1024 and 2048) become real options with the memory budget table from Stage 1 as the guide.
- **Polish and balance** (RM 20): sound and music, effects, animations for the new actions, a balance pass using headless simulation, profiling at 5000 or more people.
- **Hooks only** (RM 20b, 16.10): interfaces for an optional rewarded ad (a small bonus that never breaks balance) and cosmetic skins. They need an APK update and are built last.

**Out:** multiplayer and cloud saves (decided no), pay-to-win of any kind, new races (after this stage).

## Technical notes
- Profile and save files are versioned separately; achievements never depend on world save layout.
- Big maps need the chunk-level pathfinding from Stage 11 and probably more lazy layers; do the memory test before promising sizes.
- Each ad or skin hook is a plain interface with a no-op default so the game runs without them.

## Done when
- An achievement unlocks a new secret node in the radial tree on the next run.
- A Large map runs a long settlement session within the frame-time budget.
- A full run is stable for hours, and saves from older versions still load.

## Open questions
1. Do custom seeds and sandbox runs count for unlocks (OPEN_QUESTIONS 25)? -> no.
2. Where do rewarded ads fit (26)? -> a small faith bonus, with a daily limit.

## Sources
GAME_DESIGN 14, 15.4, 16.9, 16.10; RM 18b, 19, 19b, 20, 20b; OPEN_QUESTIONS 25-27.
