# Stage 7. Seasons and weather

Status: rough · Depends on: stage 2, stage 3 · Sources: GAME_DESIGN 2.5, 15.3, 15.4; RM 3a, RM 18 (cold)

## Goal
The year has a shape. Spring, summer, autumn and winter change how the land looks and how hard life is. Winter is the first real threat after hunger: less food, cold, and a reason to stock up.

## Starts from
Stage 2 calendar, Stage 3 needs and berries, Stage 5 storage and planner.

## Scope
**In:**
- Four seasons of 7 days (GAME_DESIGN 15.3; the day length is decided in Stage 2).
- Look: season colour by palette or `ColorMatrixColorFilter` at draw time, never by rebuilding bitmaps (15.4). Trees turn yellow in autumn; winter adds snow tint and speckles to ground and trees.
- Weather as one state per **climate cell** (8 x 8 chunks, so a Small map is one cell), changed every 3-6 game hours. First types: clear, rain, snow, thunderstorm. Lightning may destroy one tree. Particle counts are capped.
- Rules: berries and regrowth follow the season, snow slows walking a little, winter makes each person need a **warmth** value that comes from fire or a hut (a counter, no clothing yet), and at zero warmth they weaken like hunger.
- The campfire now burns wood in cold seasons, so the settlement has a firewood need the planner knows about.

**Out:** disease, drought and hail (Stage 10 events), farming seasons (Stage 8), clothing, multiple climate cells (arrive with bigger maps), firebreaks and spreading wildfire (backlog).

## Technical notes
- Everything is a function of the calendar plus a few weather counters; no per-tile state. Snow depth, if added later, is stored per chunk.
- Weather drawing is overlay-only and has a hard particle cap.
- Winter rules must be switchable in JSON so a "no conditions" world (GAME_DESIGN 2.6) can turn them off in Stage 6 presets.

## Done when
- A full year is visible and costs under 1 ms per frame extra.
- With a test seed and no input, a pair without a hut or stored food struggles in the first winter, while a prepared settlement does not.

## Open questions
1. Is warmth a separate bar or a part of tiredness? -> separate bar, it is cheap and readable.
2. Thunder fire: only one tree per strike -> yes until fire spread is designed.

## Sources
GAME_DESIGN 2.5, 15.3, 15.4; RM 3a, RM 18.
