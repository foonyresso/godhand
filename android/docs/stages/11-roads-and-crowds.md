# Stage 11. Roads and crowds

Status: rough · Depends on: stage 5, stage 4 · Sources: GAME_DESIGN 5.4, 10, 15.1, 15.2, 15.4; RM 1 (step 1h), RM 6, RM 18b (foundation)

## Goal
The settlement scales from dozens to hundreds of people without the phone suffering, and gets its first roads. Footpaths appear where people walk, become dirt roads, and make walking faster. This is the stage that pays back the shortcuts taken in Stage 1.

## Starts from
Stage 5: planner, storage, hauling, a few hundred people possible after Stage 4 growth. Plain A* and ring searches from Stage 1.

## Scope
**In:**
- **Trails:** a per-tile walk counter (lazy `road` layer from 15.1, allocated only on chunks that have traffic). Above a threshold the tile becomes a footpath, then a dirt road; speed multipliers per surface. Overload only **slows** carriers, never blocks them (15.1).
- **Navigation:** chunk graph with `navDirty` per chunk, flow-field cache for shared goals (storage, home), A* in slices with a node limit per tick and a reused heap (15.4). The `PathService` interface from Stage 1 makes this a swap.
- **AI buckets:** 16 groups, each person thinks every 0.5-2 s; sleeping, idle and far people use a compact state.
- **Bridges and fords** at narrow river points are noted here (15.2) but need rivers; build only if the generator has them by then.
- **Benchmarks** (15.4): 5000 idle people, 1000 simultaneous carriers, p95 frame time. Results are written into the docs.
- Large map (1024) becomes opt-in once the A* scratch problem is gone.

**Out:** paved roads (need Stage 14 tech), carts (backlog), district services, congestion queues (never; only slowdown).

## Technical notes
- Hot loops use no `String`, `Pair` or temporary lists (15.4). Per-frame budgets for movement, AI and navigation; unfinished queues continue next frame.
- Do the benchmark first and the optimisation second: Stage 1's stress button is the starting tool.

## Done when
- 500 settlers on a Small map hold 50 FPS; 2000 hold 30 FPS (numbers to be confirmed on the author's phone).
- Trails appear on their own between hut, storage and trees, and walking on them is faster.
- Path replans caused by new buildings never stall a frame.

## Open questions
1. Are roads laid by a planner task or only by trampling? -> trampling only in this stage; planned roads need stone and tech.

## Sources
GAME_DESIGN 5.4, 10, 15.1, 15.2, 15.4; RM 1 (1h), 6, 18b.
