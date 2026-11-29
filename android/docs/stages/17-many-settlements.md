# Stage 17. Many settlements and rulers

Status: rough · Depends on: stage 16, stage 11 · Sources: GAME_DESIGN 4.5, 5.6, 6.4, 10 (LOD), 15.2; RM 9 (ruler, elite), RM 15, RM 18b

## Goal
One village becomes a small country. A group of colonists founds a second settlement; settlements are linked by roads and ruled by one leader. This is also where simulation levels of detail become real: far people are simplified.

## Starts from
Stage 16 defence, Stage 11 roads and scale, Stage 12 individuals.

## Scope
**In:**
- **Colonisation:** a group with a flag walks to a chosen or planner-picked spot and founds a settlement with its own storage and planner counters.
- **Ruler and a thin class layer:** leader title by stage of the settlement (chief, elder, king), simple succession rule, a few elite roles. Laws and taxes are a short list of switches with clear effects.
- **Settlement specialisation** (15.2): granary, mining hub, port; the capital balances surplus and shortage with simple routes.
- **LOD foundation** (10): far people in a compact state, settlements tick hourly, the country ticks daily; far fights count as groups.
- A **kingdom panel**: settlements, rulers, stock summary.

**Out:** diplomacy and wars between kingdoms (replaced by raids), districts, services and budget (Cities-style, backlog after this stage), trade caravans between kingdoms, religion splits.

## Technical notes
- Settlements already have counter structs since Stage 5 and Stage 9, so a second one is another instance, not a new design.
- LOD must be tested on the largest allowed map with the most people; the benchmarks from Stage 11 are extended.
- Colonists use the Stage 11 flow fields to walk long distances cheaply.

## Done when
- A map with 2-3 settlements, linked by roads, under one ruler, runs within the frame budget.
- A settlement far from the camera costs only its counters.
- Losing the capital does not crash or freeze anything.

## Open questions
1. How many settlements may exist? -> 8 at first; more with LOD proven.

## Sources
GAME_DESIGN 4.5, 5.6, 6.4, 10, 15.2; RM 9, 15, 18b.
