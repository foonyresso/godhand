# Stage 8. Fields and food stock

Status: rough · Depends on: stage 5, stage 7 · Sources: GAME_DESIGN 3.5, 15.2, 15.3, 15.4; RM 4a; feature brief `feature-briefs/rm04a-food.md`

## Goal
Food stops being "find more berries". The settlement farms, stores grain, and reasons in days of food. A hard winter is survived on a stored harvest, not luck.

## Starts from
Stage 7 seasons and cold, Stage 5 planner and real storage.

## Scope
**In** (the first steps of the RM 4a brief):
1. A single `foodDays` indicator (total rations divided by daily demand) shown in the HUD.
2. Hunting of simple game animals (a few per chunk, limited regrowth) as a gather job.
3. Fields: 4 x 4 tiles, one crop (wheat), sow in spring, harvest in autumn, about 48 rations in a normal season (factor 0.5-1.5). One record per field, updated once per day.
4. Storage batches with spoilage (max 16 batches per food type, equal days merged); grain keeps, berries and meat do not.
5. Planner rules: below 20 days of food look for a new source, below 7 enter emergency (pause optional buildings), above 45 return workers.

**Out (kept for sub-stage 8b):** second crop, smokehouse, drying rack, livestock groups (chickens, goats first), mill and bakery, trade in food, water carrying (only a "water source within radius" check).

## Technical notes
- Costs depend on the number of fields and storages, not people (GAME_DESIGN 15.4). A test with 1000 fields must show no frame spike.
- Game migration with seasons (Gemini idea, in the brief) is optional and cheap to add to the hunting step.
- The RM 4a brief is already a detailed spec; this stage's detailed version is mostly a trimmed copy of it.

## Done when
- A 20-person settlement expands its fields on its own when `foodDays` falls under 20.
- Winter is survived on stored grain; drought lowers a harvest but never to a random zero.
- A hunt does not exhaust game within a day (regrowth by biome table).

## Open questions
1. Hunting can empty the map: regrowth per biome -> a table in `world.json`.
2. Is livestock in this stage? -> no, 8b.

## Sources
GAME_DESIGN 3.5, 15.2 (smokehouse, seasonal game migration), 15.3, 15.4; RM 4a; `feature-briefs/rm04a-food.md`.
