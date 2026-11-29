# Stage 6. New world

Status: rough · Depends on: stage 5 · Sources: GAME_DESIGN 2.2, 2.3, 2.6, 15.1; RM 1 (sizes), RM 2, RM 2b

## Goal
The player chooses what kind of world to play in. A "New world" screen sets size, seed and how rich the land is, shows a small preview, and starts a run. The same seed gives the same world, and different settings feel different.

## Starts from
Stage 5: a self-building settlement on one default map. Landing choice already exists from Stage 1.

## Scope
**In:**
- New-world screen: map size Small (256) and Medium (512); seed entry plus "random"; resource richness for trees, stone and food (low, normal, high); a preview thumbnail made by the generator at 64 x 64.
- `WorldPreset` JSON with 3 ready presets (for example calm island, harsh land, rich valley). Presets set numbers only; conditions that change rules (cold, monsters, disasters) are added by the stages that own those rules.
- The start-variant control is shown with Hardcore (2 survivors) enabled and the others greyed out until Stage 12 makes survivors individuals.
- Medium map benchmark and memory test (the budget table in `01-crash-site.md` section 7.4).
- Menu flow: Continue, New world, Arena, Update, Exit.

**Out:** more biomes (snow, desert, swamp), map types (archipelago, valley), exploration and fog of war (backlog), Large and Huge maps (opt-in after Stage 11), world conditions switches (Stages 7-10 add the ones they own).

## Technical notes
- The generator already takes all parameters from `world.json`; a preset is a patch over it. The preview is the same code at a lower resolution, so it stays honest.
- Large maps wait for Stage 11: A* scratch memory (12 B/tile) is too heavy there.
- Save sections store the preset id and seed, so a loaded run shows what it started from.

## Done when
- Three presets produce visibly different maps; the same seed and preset reproduce a map exactly (hash test).
- Medium (512) generates in under 1.5 s and keeps the frame-time budget.

## Open questions
1. Is exploration (fog) part of this stage? -> no, it is a backlog item; the full map stays visible.
2. Do presets lock the seed? -> no; the seed is separate.

## Sources
GAME_DESIGN 2.2, 2.3, 2.6, 15.1; RM 1, 2, 2b.
