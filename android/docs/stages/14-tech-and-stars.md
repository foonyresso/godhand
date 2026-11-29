# Stage 14. Tech tree and stars

Status: rough · Depends on: stage 12, stage 13 · Sources: GAME_DESIGN 6, 16.3, 16.4; RM 11; OPEN_QUESTIONS D (13-18)

## Goal
The radial tech tree appears, starting at the centre with almost nothing known. The settlement researches rings 1-3 and unlocks buildings, recipes and upgrades. Buildings get 0-3 stars that settlers raise on their own.

## Starts from
Stage 13 crafts and items, Stage 12 skills and start variants.

## Scope
**In:**
- `tech.json`: nodes with `ring`, `branch`, `requires`, `unlocks`. **Only rings 1-3** (village and medieval level) are written; each later ring gets its own brief when we get there (16.3).
- Draft branches (to be reviewed): Survival and Agriculture, Craft and Industry, War, Medicine and Life, Arcane (empty until Stage 18), Exploration and Space (empty until Stage 19), Society and Faith, Trade and Logistics. Cross links need two neighbouring nodes (hybrid tech); only a few in early rings.
- Research points come from a simple source first (a gathering place or a library-like building, plus a researcher job); an automatic planner rule picks the next node.
- Start knowledge by variant: Hardcore knows nothing, the others get a few nodes (16.2).
- A radial tree screen drawn from ring and branch angle with `Canvas`.
- **Building levels:** each building has 0-3 stars with costs per star; settlers upgrade them as tasks (16.4). Era upgrades are noted in the data (`forms` per era) but the first era only has one form.

**Out:** later rings, secret nodes from achievements (Stage 20), knowledge loss (OPEN_QUESTIONS 15, decide before this stage becomes detailed), era upgrade deadlock rules (needs the first second era).

## Technical notes
- Radial layout is code; nodes and costs are JSON. Validation rejects unknown unlock types.
- Planner caps simultaneous upgrades (OPEN_QUESTIONS 16) from the start to avoid the deadlock.
- A tech check must be cheap: unlocked sets are bit sets per settlement.

## Done when
- Starting from nothing the settlement reaches the end of ring 1 and part of ring 2 on its own, and new buildings appear in the planner.
- Stars rise on at least three building types.
- The tree screen opens and closes without a frame hitch.

## Open questions
1. Final branch list and ring count (OPEN_QUESTIONS 13) -> 8 branches, 6-8 rings, refined ring by ring.
2. Can knowledge be lost (15)? -> yes for unwritten knowledge; schools and books protect it (design idea, build later).

## Sources
GAME_DESIGN 6, 16.3, 16.4; RM 11; OPEN_QUESTIONS 13-18.
