# Stage 1. Crash site

Status: built (steps 1a-1h merged); automated checks A1-A8 pass in CI; phone checks B1-B10 are waiting for the author · Depends on: nothing (first stage)
Takes over: ROADMAP stage 1 (map) and the thinnest slices of RM 3 (two people), RM 4 (gathering), RM 5 (first building)
Design sources: GAME_DESIGN 2.1, 3.2, 10, 15.1, 15.4, 16.1, 16.2 (Hardcore), 16.6

## 1. Goal

Two survivors crash-land on a real tile map. With **no input from the player** they light a campfire, chop trees, break boulders, carry everything to the wreck and build the **first hut**.

That is the whole stage: no hunger, no night, no children, no enemies. It is the thinnest line through the game: **map -> people -> resources -> building**. Every later stage widens one part of this line.

What the player does: picks the landing spot, moves the camera, changes speed, and may drop a meteor. The rest is watching.

## 2. What the game starts from

| Item | Start state |
|---|---|
| Map | Generated from a seed. Small: 256 x 256 tiles, tile = 16 units, so 4096 x 4096 units. One temperate biome set. |
| Site | Chosen by the player (tap) or by the "random good place" button. Trees and boulders within 3 tiles are cleared, ground within 2 tiles becomes scorched. |
| Wreck | Ship wreck, 3 x 2 tiles, indestructible. It is also the **only stockpile**. |
| Survivors | 2 people: one man, one woman, random names, random skin and hair. Adults, no skills yet. |
| Stock | 0 wood, 0 stone (Hardcore feel, `startStock` in JSON). |
| Buildings | None. No campfire, no house. |
| Time | Sim time in seconds only. No day, no night, no calendar (Stage 2). |

## 3. What the player sees (one run, at x1)

| Time | Event |
|---|---|
| 0:00 | Map appears, zoomed out. Hint: "Choose the crash site". Tap -> green marker (ok) or red marker with the reason (water, too few trees nearby). Confirm. |
| 0:03 | Wreck and two survivors appear, a short smoke and screen-shake. Camera zooms to the site. |
| 0:05 | Goals panel: "1. Light a campfire: wood 0/6". Survivors walk to the nearest trees. |
| ~0:18 | Wood reaches 6. One survivor builds the campfire (8 s of work), the other keeps gathering. |
| ~0:26 | Campfire is lit. Goal 2: "Build a hut: wood 0/12, stone 0/8". One survivor switches to boulders. |
| ~1:35 | Materials are ready. A construction site appears 3-7 tiles from the campfire. One survivor builds it (30 s of work, 3 visible frames). |
| ~2:05 | "First shelter is ready" toast. Goals panel: "Stage 1 complete". Survivors keep stocking wood and stone up to a target, then wander near the fire. |

Estimate from a small throw-away model (two workers, 2 tiles/s, 4-12 tiles to trees, 6-16 to boulders; not the real sim): campfire done at ~26 s, hut done at ~127 s at x1 (about 25 s at x5). These are defaults only; acceptance uses a wide band (see B3).

## 4. Scope

### In scope
- **Map:** tile layers, chunks, generator, memory budget test.
- **Rendering:** chunk bitmap cache for the ground, one-pixel-per-tile overview for far zoom, objects and people y-sorted on top.
- **People:** a small SoA array, a job state machine, tile pathfinding, node reservation.
- **Buildings:** wreck, campfire, hut, with construction sites.
- **Fixed-step simulation** with pause, x1, x2, x5 and render interpolation.
- **HUD:** wood and stone counters, speed buttons, goals panel, a "Склад" button (stock window), tap a person for the card (no activity list), toasts.
- **God power:** the existing meteor, as a map-object destroyer.
- **Content:** four new JSON files (world, buildings, people, art) loaded with validation and bundled fallback.
- **Tooling:** frame-time p95 and GC readout, stress button (spawn dummy walkers), JVM unit tests in CI.
- **The old arena stays** as a separate menu entry ("Arena") on the old flat world.
- **Safe updates:** the updater does not install in the middle of a play session (see 7.9).

### Out of scope (each has a later stage)
| Not now | Where |
|---|---|
| Hunger, food, sleep, death | Stage 3 |
| Day and night, calendar, seasons, weather | Stages 2, 7 |
| Save and load, continue | Stage 2 |
| New-world screen, other sizes, biomes, seed entry | Stage 6 |
| Planner, real storage building, hauling materials to sites | Stage 5 |
| Children, more people | Stage 4 |
| Roads, flow fields, hierarchical paths, AI buckets | Stage 11 |
| Ore veins, mines, tools | Stage 13 |
| Monsters, raids, health and damage to people | Stages 15, 16 |
| Faith and costs for powers | Stage 9 |
| Fog of war, exploration | backlog (see index) |
| Person card, names on tap | Stage 12 |
| Sound, music, tree regrowth, stumps | Stage 20 |

## 5. Rules and numbers (all tunable defaults, all in JSON)

| Parameter | Default | Note |
|---|---|---|
| Map | 256 x 256 tiles, chunk 32 x 32 tiles | width and height must be multiples of 32 |
| Tile / world unit | 16 units = 1 tile; 1 unit = 1 px at zoom 1 | people positions are floats in units |
| Sim step | 1/30 s, at most 8 steps per frame | speeds: pause, x1, x2, x5 |
| Survivor speed | 2 tiles/s (32 units/s) | old arena units walk 34-42 units/s |
| Carry capacity | 3 items of one kind | |
| Tree | 3 wood; 2.5 s per wood | one trip per tree |
| Boulder | 6 stone; 3.5 s per stone | two trips per boulder |
| Campfire | 1 x 1 tile, 6 wood, 8 s of work, blocks walking | flame has 2 animation frames |
| Hut | 2 x 2 tiles, 12 wood + 8 stone, 30 s of work, `housingSlots` 2 (stored, unused) | blocks walking |
| Wreck | 3 x 2 tiles, soft cap 200 per resource | indestructible, also by meteor |
| Stock target after the hut | 20 wood, 10 stone | then survivors wander |
| Wander radius | 5 tiles around the campfire | |
| Pause between jobs | 0.5 s | planner tick every 0.5 sim-s |
| Meteor | radius 8 tiles, free, no cooldown | destroys trees, boulders, campfire, hut; **people are not hurt in Stage 1** |
| Node search radius | 40 tiles from the person | then "nothing in reach" message |

### Generator targets (checked by a test over 50 seeds)
| Metric | Range |
|---|---|
| Water share | 15-45 % of tiles |
| Walkable land | at least 40 % of tiles |
| Trees | 8-25 % of grass tiles, clustered into forests (not uniform dots) |
| Boulders | 0.5-2 % of land tiles, more near mountains |
| Mountains (rock, blocked) | 5-15 % of tiles |
| Valid landing site | exists for 100 % of seeds (if the search fails, widen it; if still nothing, use seed + 1) |

A site is valid when it is grass, at least 24 tiles from the border, and a flood fill over walkable tiles reaches at least 12 trees and 4 boulders within 10 tiles. This stops "enclosed by water" and "no stone" starts before they happen.

## 6. Data (JSON content pack)

New files in `android/content/`. The CI manifest picks up every `*.json` there, so they ship as a content release; the code that reads them needs the new APK (see 7.9).

**Validation rules:** unknown ids, negative numbers, missing keys or wrong types reject the **whole file**; the game falls back to the bundled copy and shows a one-line warning. Nothing is half-applied.

| File | Holds |
|---|---|
| `world.json` | map size, generator parameters, ground types, object types, landing rules |
| `buildings.json` | building types, size, cost, work time, `startPlan` |
| `people.json` | speed, carry, work rates, name lists, wander and planner constants |
| `art_world.json` | sprite recipes (same rectangle-list format as `sprites.json`), tile palettes, animation frames |

`world.json` (shape only):
```json
{
  "map": {"width": 256, "height": 256},
  "ground": [
    {"id": "deep_water", "walkable": false, "colors": ["#1f4f8a", "#235a9c"]},
    {"id": "grass",      "walkable": true,  "colors": ["#42764a", "#3a6c42", "#4e844e"]}
  ],
  "objects": [
    {"id": "tree",    "blocks": true, "resource": "wood",  "amount": 3, "secondsPerUnit": 2.5},
    {"id": "boulder", "blocks": true, "resource": "stone", "amount": 6, "secondsPerUnit": 3.5}
  ],
  "gen": {"octaves": 4, "waterLevel": 0.34, "forestDensity": 0.18, "boulderDensity": 0.012},
  "landing": {"minBorderDistance": 24, "minTrees": 12, "minBoulders": 4, "radius": 10}
}
```

`buildings.json` (shape only):
```json
{
  "types": [
    {"id": "campfire", "size": [1, 1], "cost": {"wood": 6},            "work": 8,  "blocks": true},
    {"id": "hut",      "size": [2, 2], "cost": {"wood": 12, "stone": 8}, "work": 30, "blocks": true, "housingSlots": 2}
  ],
  "startPlan": ["campfire", "hut"]
}
```
`startPlan` is a **throw-away** ordered list. Stage 5 replaces it with the planner.

## 7. Technical approach on the existing engine

### 7.1 What exists today
`World.kt` is a pure-Kotlin SoA simulation of the arena (units, houses, projectiles, a 67 x 42 search grid, variable `dt`). `GameView.kt` (one 19 KB file) does everything else: camera, touch, menu, toolbar, drawing. `Sprites.kt` builds one 16 x 16 cell atlas from `sprites.json`. `Content.kt` and `Updater.kt` ship JSON in chunks via GitHub releases. There are no tests and no extra libraries.

### 7.2 Package layout
Keep the flat package for existing files; put new code in sub-packages so the new game does not become a second blob.

| Package | Content | Rule |
|---|---|---|
| `game` | `GameMap`, `WorldGen`, `Pathfinder`, `People`, `Buildings`, `Planner`, `GameSim` | **pure Kotlin, no `android.*` imports**, runs on the JVM in tests |
| `content` | config classes, JSON parsing and validation | the only place that touches `org.json` for the new files |
| `render` | `MapRenderer`, `WorldAtlas`, `Camera` | uses `android.graphics` |
| `ui` | `PlayScreen`, `Hud`, `GoalsPanel` | |

### 7.3 Screens
Split `GameView` into a host (frame loop, touch dispatch, menu) and a small `Screen` interface (`update`, `draw`, `onTouch`, `onBack`). The old code moves **unchanged** into `ArenaScreen`. The new game is `PlayScreen`. `Camera` (pan, pinch, clamp, screen/world conversion) is extracted from `GameView` and used by both. Menu: Continue (only while a session is alive in memory), New game, Arena, Update, Exit. Back from play returns to the menu and keeps the session paused in memory (it is lost if Android kills the process; saving is Stage 2).

### 7.4 Map layers (GAME_DESIGN 15.1)
Index = `y * width + x`. Dense layers, allocated once:

| Layer | Type | Meaning |
|---|---|---|
| `ground` | ByteArray | ground type id |
| `obj` | ByteArray | 0 none, 1 tree, 2 boulder (ids are stable, more later) |
| `objAmt` | ByteArray | resource left in the object |
| `bld` | ShortArray | building id + 1, 0 = none |
| `nav` | ByteArray | 1 = walkable, derived from the three above, updated on change |
| `reservedBy` | ShortArray | person id + 1 holding the node, 0 = free |

The `road` layer from 15.1 is **not** allocated yet (Stage 11, lazily). Variants for drawing come from `hash(x, y, seed)`, nothing is stored.

Per-chunk counters `chunkNodes[type][chunk]` (ShortArray) are updated whenever an object appears or disappears. Searching for "nearest tree" walks chunk rings outward, skips chunks with count 0, and only scans tiles of non-empty chunks. This is the by-type resource index from GAME_DESIGN 10, at chunk granularity.

**Memory budget** (a unit test prints and asserts it; layers 6 B/tile + reservation 2 B/tile):

| Map | Tiles | Layers + reservation | A* scratch (12 B/tile) | Overview bitmap (4 B/tile) |
|---|---|---|---|---|
| Small 256 | 65 536 | 0.5 MB | 0.8 MB | 0.25 MB |
| Medium 512 | 262 144 | 2 MB | 3 MB | 1 MB |
| Large 1024 | 1 048 576 | 8 MB | 12 MB | 4 MB |
| Huge 2048 | 4 194 304 | 32 MB | 48 MB | 16 MB |

Small and Medium are fine as they are. A* scratch on Large and Huge is too heavy, which is one reason Stage 11 replaces it with chunk-level search. The chunk bitmap cache (7.6) is capped separately.

### 7.5 Generation
Pure integer-hash value noise (no `java.util.Random`, no float-order surprises), smooth interpolation, 4 octaves. Three fields: elevation, moisture, rockiness. A radial falloff keeps water around the border so the edge looks natural and the playable land is one blob. Order: ground -> objects -> landing search. Trees follow moisture and a clustering noise (forests, clearings). Boulders follow rockiness. Runs in one pass, expected well under 300 ms for 256 x 256; if it ever exceeds that, move it to a worker thread with a loading bar. One RNG stream per system: worldgen uses `seed`, the sim uses `seed xor CONST`. Never `Math.random`.

### 7.6 Rendering
- **Atlas.** `WorldAtlas` is built from `art_world.json`. The current builder only supports 16 x 16 cells, so it is extended to sprites of N x M cells (hut 2 x 2, wreck 3 x 2). Nearest-neighbour filtering as now.
- **Ground.** Chunks of 32 x 32 tiles are baked into 512 x 512 px `RGB_565` bitmaps (0.5 MB each) in an LRU cache of at most 24 (12 MB). Ground has no alpha and nothing animated, so chunks are baked once.
- **Overview.** One bitmap with 1 px per tile (0.25 MB for Small), objects baked in as dark pixels. Used when the visible chunk count would exceed the cache (about zoom below 1.0 on a 2400 x 1080 screen). Updated by `setPixel` when an object disappears.
- **Objects and people.** Drawn per frame for the visible tile rectangle only, row by row so people sort between trees. Reuse the existing counting-sort-by-y idea. Skipped at overview zoom. Budget: about 4000 draw calls per frame; if exceeded at zoom 1, raise the overview threshold.
- **Camera.** Zoom limits: minimum is the zoom at which the map just covers the screen (about 0.59 for Small on a 2400 x 1080 screen), maximum 4. Start zoom 2 on the site. Pan clamps to the map. Pinch keeps the focus point (existing code).
- **No allocation in the frame loop.** Rect arrays and bitmaps are prepared up front.
- **Interpolation.** People keep `prevX/prevY` and draw `prev + (cur - prev) * alpha`, so a 30 Hz sim looks smooth at 60 Hz and at x5.

### 7.7 Simulation
- **Loop:** accumulator, fixed step, capped steps per frame. The frame reports `alpha` to the renderer. The arena keeps its variable `dt`.
- **People (SoA):** `x, y, prevX, prevY` (float units), `state, jobKind, jobTile, timer, carryKind, carryAmt, sex, nameIdx, variant, facing`, plus a pooled path buffer (`PATH_CAP` tiles per person, index into one big IntArray). Capacity constant is 6000 so the stress test needs no resizing; only 2 slots are used in play.
- **States:** IDLE, WALK_TO_NODE, WORK_NODE, WALK_TO_STOCK, DEPOSIT, WALK_TO_SITE, BUILD, WANDER.
- **Planner tick (every 0.5 sim-s, central, not per person):** for each idle person: (1) a construction site without a builder -> build it; (2) otherwise gather the resource with the biggest deficit, where deficit = needed - stock - in-flight (the amount other workers already carry or are walking to fetch); (3) otherwise wander. Needed comes from the next unbuilt `startPlan` entry, then from the stock targets.
- **Construction (Stage 1 shortcut):** when the stock covers the cost, the cost is **deducted at once**, a site appears, a builder walks there and works. No material hauling yet (Stage 5 adds it). Site search: spiral outward from the campfire over free `size + 1 tile margin` rectangles, 3-7 tiles away, then check that an A* path from the wreck to the site exists before committing.
- **Reservation (15.1):** a node is reserved by the first worker (`reservedBy`) and released on finish, abort, timeout (60 sim-s) or when the node is destroyed. A build site has one builder.
- **Pathfinding:** A* on `nav`, 8 neighbours, no corner cutting, integer costs 10 / 14, binary heap in a preallocated IntArray, a visited-stamp array so nothing is cleared per query, a node budget per query (20 000). The goal is a **predicate** ("adjacent to node X" or "this tile"), because trees and boulders are blocking tiles themselves. A global `navVersion` increments when `nav` changes; a person checks the next waypoint every tile and replans if it became blocked. Failure -> the node is blacklisted for that person for 20 sim-s, the activity line shows the reason. The planner calls an interface (`PathService`) so Stage 11 can swap the implementation.
- **Meteor:** clears `obj`, `bld`, updates `nav`, `chunkNodes`, `reservedBy`, overview pixels; any person whose job target vanished gets `IDLE` and replans. A building under the blast is removed (the wreck is not).
- **Stress mode (debug only):** spawns N dummy walkers that move with local steering and no pathfinding, to measure sim and draw cost on the new map. They are not used by gameplay.

### 7.8 Tests (new in this stage)
Add JUnit to `app/build.gradle.kts` (`testImplementation`), plus `org.json:json` for parsing tests, and a CI step `gradle testDebugUnitTest` in `android.yml` (runs on pull requests too). Because `game` has no Android imports, these tests run on the JVM in seconds. See section 8, group A.

### 7.9 Content pack and APK interplay
- New JSON files are bundled as assets (`assets.srcDir("../content")` already covers `android/content`), so the new APK always has a valid copy.
- CI sets `minShell` on the content release when `android/app` changed in the same push, so an old APK never downloads a schema it cannot read. Keep every Stage 1 PR that changes a JSON schema together with the code that reads it.
- **Updater risk found while planning:** after a download the updater calls `install()` on its own, and on Android 12+ the install is silent. That would kill a run in progress, and Stage 1 has no save. Fix in step 1a: the updater downloads as before but waits to install until the game is in the menu (a callback `canInstallNow()`). Stage 2 replaces the wait with "autosave, then install".

### 7.10 Parts that are deliberately throw-away or naive
| Part | Why it is fine now | Replaced in |
|---|---|---|
| `startPlan` script | two buildings only | Stage 5 (planner) |
| Instant material deduction | no hauling to sites yet | Stage 5 |
| Wreck as the only storage | one settlement point | Stage 5 |
| Plain A*, 12 B/tile scratch | 2 workers, Small map | Stage 11 |
| Meteor ignores people | no health yet | Stages 15, 16 |
| Chunk counter search by rings | fine up to hundreds of workers | Stage 11 if profiling says so |

Parts that **stay**: map layers, generator, fixed-step loop, people SoA, atlas, config validation, camera and screen split, unit-test setup.

## 8. Steps (small PRs) and acceptance checks

| Step | PR content | Done when |
|---|---|---|
| 1a | Screen split (`ArenaScreen` moved verbatim, `PlayScreen` placeholder), `Camera` extracted, new menu, JUnit in Gradle and CI, updater waits for the menu | Arena plays exactly as before (1000 vs 1000 works), CI runs one test, a downloaded update does not install while a play screen is open |
| 1b | `GameMap`, `WorldGen`, memory budget test, "New game" shows the ground with a per-frame simple draw, seed in the debug line | 256 x 256 island scrolls and zooms; water, sand, grass, mountains visible; group A map tests pass |
| 1c | `WorldAtlas`, tile variants, chunk cache, overview, frame-time p95 and GC readout | frame p95 within budget at every zoom, chunk cache never above 24 bitmaps |
| 1d | Trees and boulders: generation, drawing, chunk counters, multi-cell sprites, landing search | forests and boulders visible, valid landing found for all test seeds |
| 1e | Landing UI, wreck, two survivors, fixed-step loop, speed buttons, wander with A* | survivors appear after confirm and walk around; pause and x5 work; no jitter |
| 1f | Gathering: nodes, reservation, carrying, deposit, counters, activity line | wood and stone counters rise, trees disappear, no two people chase one tree |
| 1g | Construction: campfire and hut, goals panel, toasts | the full playthrough from section 3 completes with no input |
| 1h | Meteor on the new map, stress button, soak run, tuning of numbers | all checks below pass |

### Group A. Automated (JVM unit tests, run in CI)
| # | Check |
|---|---|
| A1 | Same seed gives an identical map (hash of all layers) on repeated runs; different seeds differ. |
| A2 | For 50 seeds every generator metric in section 5 is inside its range and a valid landing exists. |
| A3 | A* on crafted maps: finds a shortest path, never crosses blocked tiles, never cuts corners, returns "no path" within the node budget when enclosed, supports the "adjacent to node" goal. |
| A4 | Reservation: two workers never hold the same node; a destroyed node releases its reservation. |
| A5 | Headless run of `GameSim` with default JSON: campfire and hut are `DONE` within 600 sim-s on 20 seeds; wood and stone are conserved (gathered = stock + carried + spent). |
| A6 | Determinism: same seed and the same 2000 steps give the same state hash. |
| A7 | Config validation rejects unknown ids, negative numbers, missing keys; fallback keeps the game usable. |
| A8 | Memory budget numbers from 7.4 are asserted for the four map sizes. |

### Group B. On the phone (by the author, using the debug line)
| # | Check |
|---|---|
| B1 | Menu -> New game: the map is ready in under 1 s; pan and pinch are smooth; the camera cannot leave the map; no void shows at the minimum zoom. |
| B2 | Tapping water gives a red marker and a reason; confirm is disabled. A good tap gives green; "random good place" works. |
| B3 | With no input the campfire is built in 15-60 s and the hut in 1.5-5 min at x1 (about a fifth of that at x5). |
| B4 | The HUD counters match what the survivors visibly carry and drop; the activity lines are correct and readable. |
| B5 | Pause, x1, x2, x5 work; at x5 survivors do not teleport or jitter. |
| B6 | Meteor on a tree that is being chopped or on the hut site: survivors recover and pick another job within 2 s; nothing freezes. If every tree in reach is gone the panel says so and survivors wait. |
| B7 | Frame rate: 50 FPS or more at every zoom with the survivors; with 2000 stress walkers 50 FPS or more; with 5000, 30 FPS or more (RM 1 targets). Record p95 frame time. |
| B8 | Soak: 30 min at x5 with no crash, no frozen survivor, and no growth of more than 10 MB in memory; GC count per minute stays low and flat. |
| B9 | Arena: "1000 vs 1000" and "5000 vs 5000" still work and reach the same FPS as before. |
| B10 | An update that arrives during play is downloaded but installs only after returning to the menu. |

Stage 1 is **done** when A1-A8 pass in CI, B1-B10 pass on the author's phone, and the Android README, ROADMAP status and `stages/README.md` are updated.

## 9. Risks

| Risk | Mitigation |
|---|---|
| Start is walled in by trees, water or rock | Landing validation uses a flood fill; the crash clears trees around the wreck; the hut site must pass an A* check |
| Chunk bitmaps eat memory | RGB_565, LRU of 24, overview below zoom 1, p95 and memory readout in the debug line |
| Per-frame object drawing is slow on weak phones | Draw-call budget; the overview threshold can be raised; objects can be baked into chunks later (they rarely change) |
| `GameView` split breaks the arena | Code moves verbatim; check B9 and a smoke test in PR 1a |
| A schema change in JSON hits an old APK | `minShell` plus bundled fallback plus whole-file validation |
| Update kills a run | Step 1a (updater waits); real fix in Stage 2 |
| Throw-away parts become permanent | Section 7.10 lists them; each has a named replacement stage |

## 10. Open questions (defaults are used unless you change them)

1. **Landing:** tap to choose with a "random good place" button (16.1 says the player chooses) -> yes. If it costs too much, ship auto-pick first and add tapping later.
2. **Arena:** keep it as a menu entry -> yes, it is the combat test bed until Stage 15.
3. **Meteor and people:** harmless to survivors in Stage 1 -> yes, until health exists.
4. **Map size:** 256 x 256 as the only size -> yes; Stage 6 adds a choice.
5. **Hut or shack:** the doc and UI say "hut" ("Хатина") for the first building; 16.1 calls the same thing "first shack" -> same object.
6. **Time scale:** Stage 1 uses seconds only. The day length in GAME_DESIGN 15.3 (8 s) is **not** used; see Stage 2. Stage 1 logs the average duration of a gather trip so that decision has data.

## 11. Author ideas
- (add here)

## 12. Merge summary
Not merged with other authors yet. Changes against the old plan: the big map, two people, gathering and the first building are one stage instead of four; ore veins (old step 1e) move to Stage 13; the chunk navigation graph (old step 1h) moves to Stage 11 because two workers do not need it; the old "port the arena fight to the new map" (old step 1g) is replaced by keeping the arena as its own screen.
