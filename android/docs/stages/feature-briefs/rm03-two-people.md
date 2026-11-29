# Stage 3. Two people and daily life

> **Feature brief kept as a source** (ROADMAP stage RM 3). It is used by development stages 2, 3 and 4 (see `../README.md`). It uses the old RM stage numbers: "stage 1" here means RM 1 (map), not development Stage 1. Stage 1 of the new plan takes only a thin slice of it.

Status: not started · Depends on: stage 1 (map), stage 2b (conditions) · Sources: Gemini round 3 (detail), GPT-6 round 3 (constraints)

## 1. Short description
The central hearth spawns a man and a woman (adults). They walk to bushes, gather berries, eat, sleep near the hearth at night, and survive several game days on their own. This is also the base for save/load, fixed-step simulation and AI buckets.

## 2. Detailed spec
- **Player view:** two 16x16 characters leave the hearth, gather, return. Day/night tint is stage 3a; at this stage sleep follows a simple "tired" need.
- **Numbers (GAME_DESIGN 15.3):** adults start at age 3.5-4 years; speed 1 tile per 0.5 s (tune); eat 1 ration/day; starting stock 20 rations; berry bush 3 rations, regrow 5-7 days; critical hunger every ~2 game days without food.
- **Data (JSON):** `PersonData` with needs, speed, carry limit. Validation: only known need types.
- **Simulation:** SoA arrays `x`, `y`, `state` (0 idle, 1 go to food, 2 eat, 3 sleep, 4 carry), `needFood`, `needSleep`, `sex`, `birthDay`. Permanent person id separate from array slot (`id -> recordIndex`). AI runs in 16 buckets, each person thinks every 0.5-2 s; far or idle people use a compact state.
- **Food search:** nearest berry bush via spatial grid by resource type; the target is **reserved** by the first worker; reservation times out.
- **Fixed step:** simulation at fixed dt, x5 speed runs more steps, with a per-frame step cap.
- **Minimal save/load:** binary snapshot of arrays plus header with format version. Autosave in slices.
- **Housing:** `housingSlots` field exists but is only the hearth at this stage.
- **Performance:** no heap allocation in the hot loop; benchmark 5000 idle people must hold (spawn them with the debug button).
- **Steps:** (a) SoA for two people and spawn at hearth; (b) food search through grid with reservation; (c) state machine hunger -> search -> gather -> eat -> sleep; (d) fixed step and buckets; (e) save/load with version header.
- **How to check:** run on Small map; both people never freeze, find berries, sleep when tired, survive 10 game days; save, restart, load gives the same state; 5000 debug people keep p95 frame time within target.

## 3. Author ideas
- (add here)

## 4. Open questions
1. Does a person without food die or only weaken first? -> weakens (work speed down), dies after about 6 days at zero.

## 5. Merge summary
Gemini: state machine and step list. GPT-6: adult start, reservation, buckets, save and fixed step moved here.
