# Stage 5. Planner and storage

Status: rough · Depends on: stage 4 · Sources: GAME_DESIGN 3.3, 5.2, 5.3, 15.1, 16.4, 16.6; RM 4, RM 5

## Goal
The settlement decides what to build by itself, and the player can see why. Materials are physically carried to a real storage and from storage to construction sites. This replaces the throw-away parts of Stage 1 and the tiny builder rule of Stage 4.

## Starts from
Stage 4: a growing family, huts, the wreck as the only stockpile, the `startPlan` script, instant material deduction.

## Scope
**In:**
- **Planner v1.** Rules in `needs.json`: condition -> building -> priority, using only condition types the code knows (validation rejects unknown ones). Runs every few seconds per settlement, never per person.
- **Tasks** with a reason, a deadline, reserved resources and a cancel condition (15.1, 16.6). A goals panel lists them; a "why is nothing being built" panel explains blocked tasks.
- **Buildings (3-4 kinds first):** hut, storage shed, woodcutter's post, stonecutter's post (campfire and the wreck already exist). `buildings.json` grows `forms` and `levels` fields as empty slots so stars (Stage 14) fit later.
- **Real storage:** capacity, reservation of stock and of free slots (15.1); the wreck stays as the first storage.
- **Hauling:** construction sites request materials; people carry them from storage. Gathered goods go to the nearest storage.
- **Free gathering (done early, in the Stage 1 fix):** with no task, people keep gathering for the stock up to a cap; any task (a site, a missing resource) always wins. Stage 5 keeps this as the lowest job priority.
- **Stock window (done early):** all resources live in the "Склад" window, never as HUD icons. New resource kinds only need a name and a colour in `PersonInfo`.
- **Jobs:** a short table of job kinds with weights (gather wood, gather stone, gather food, build, haul); the planner assigns by need. Per-person priorities come with Stage 12.
- **Site finder v2:** cluster around the settlement centre, keep a margin, check an A* path to the site (the Stage 1 check, generalised).

**Out:** roads, districts and services (Cities-style zones, backlog), repair and decay (backlog), stars and era upgrades (Stage 14), per-person job priorities (Stage 12).

## Technical notes
- Planner runs on settlement counters (stock, population, open tasks), so cost depends on the number of settlements, not people.
- Reservation of storage slots is new work: a worker reserves both the item and the place where it will be put.
- A planner deadlock is the main risk (GAME_DESIGN 15.1): every task has a reason and a timeout, and the debug panel must be able to say why each open task is stuck.

## Done when
- From 2 people to about 10, with no input, the settlement grows to 5-6 buildings (RM 5 criterion) and never gets stuck waiting on a resource that nobody gathers.
- Killing every tree near the settlement with meteors shows "need wood: no trees in reach" instead of a silent freeze.
- The `startPlan` script and instant deduction are gone from the code.

## Open questions
1. How many building types are first? -> hut, storage, woodcutter, stonecutter.
2. Can the player queue a building by hand? -> no; the player is a god, not a manager (a "nudge" could be a god power in Stage 9).

## Sources
GAME_DESIGN 3.3, 5.2, 5.3, 15.1, 16.4, 16.6; RM 4, RM 5.

## Progress (slice 1: planner v1, storage cap, "why" panel)
- `buildings.json` key `planner`: rules `{id, build, priority, limit, reason, when[]}`. Condition types the code knows: `none`, `done`, `housing_short`, `stock_full`. Unknown types or buildings reject the whole file (fallback to the bundled copy). The `startPlan` script and the Stage 4 hut rule are gone; the old order campfire -> hut -> more huts is now three rules.
- `GameSim.plannerTick` runs every planner tick (0.5 s), cost depends on the number of rules, not people. One site at a time; the first rule with no site is the head and is paid when the stock and a place allow. `planLines` holds a status per rule: building N%, waiting, queued, "бракує: дерево 3/12", "дерев на карті немає", "немає вільного місця".
- New building `shed` (storage shed): +100 storage of each resource (`storage` in `buildings.json`). `stockCap()` = wreck cap + sheds. Rule `storage` builds one when wood or stone fills 80% of the cap (up to 4).
- HUD panel under the people list shows the rules that hold now with their reason and status.
- Still to do in Stage 5: real storage with slots and reservation, hauling from storage to sites, woodcutter and stonecutter posts, job table with weights, tasks with deadlines and cancel conditions, site finder v2.

## Progress (slice 2: posts and nearest drop-off)
- Two new buildings in `buildings.json`: `woodpost` (woodcutter's post) and `stonepost` (stonecutter's post). Each is a drop-off and has `boost {resource, radius, speed}`: gathering that resource within 14 tiles of a finished post is 1.5 times faster (the best post counts, they do not stack).
- Gathered goods now go to the nearest finished drop-off (the wreck, a shed or a post), not always to the wreck. The stock is still one number per resource; real slots and hauling from storage to sites stay for the next slice.
- New condition type `population_at_least {count}`. Rules: woodcutter's post at 4 people, stonecutter's post at 6 (limit 2 each).
- Posts are placed where the resource is thickest (best of up to 40 free spots within 12 tiles of the campfire, by objects within 8 tiles).
- Still to do: real storage with slots and reservation, hauling from storage to sites, job table with weights, tasks with deadlines and cancel conditions.
