# Stage 13. Ores and crafting

Status: rough · Depends on: stage 5, stage 12 · Sources: GAME_DESIGN 3.1, 3.2, 3.4, 15.2, 16.7; RM 1 (step 1e), RM 10

## Goal
Stone is no longer the end of the road. Ore veins in the mountains, mines, a smelter and a forge turn rock into metal, and metal into tools. Tools make workers visibly faster, so progress is felt without any new screen.

## Starts from
Stage 5 storage and planner, Stage 12 skills.

## Scope
**In:**
- **Ore veins** in the generator (the old Stage 1 step 1e): copper, tin, iron and coal first, placed in mountains, hidden until found by a worker nearby, then shown on the map. Defined in `world.json` object types.
- **Mine** building on a vein with one or two depth levels; deeper means rarer ore and a small collapse risk (no monsters yet).
- **Recipes** in `recipes.json` (known resource and building ids only): wood to planks, stone to brick, iron ore plus coal to iron, iron to tool. First buildings: sawmill, smelter, forge.
- **Items and equipment:** 4 slots per person (weapon, armor, tool, trinket), quality 0-4, items as ids in a pool (16.7). Tools raise gather speed. Items occupy storage and are carried like resources.
- Worker gets a **trade** (miner, smith) from skills and the planner; a second tier of job weights.

**Out:** bronze and steel (later rings of Stage 14), mithril and rarer ores, trade and money, salt (15.2, later), weapon and armour use in combat (Stage 16), loot from monsters (Stage 15).

## Technical notes
- Ore objects use the existing `obj` layer ids; chunk counters give the nearest vein.
- A recipe is data, but a new kind of effect still needs code. Validation rejects unknown ones.
- Storage and hauling from Stage 5 must handle items with quality; keep stacks as (id, quality, count).

## Done when
- A mine produces iron, the forge makes a tool, and the tool measurably raises the owner's gather rate.
- A deposit runs out and the planner reacts (new vein or another resource).

## Open questions
1. Do ore veins need exploration? -> they must be found; a worker passing within 3 tiles reveals one (a light form of discovery without fog of war).

## Sources
GAME_DESIGN 3.1-3.4, 15.2, 16.7; RM 1 (1e), 10.
