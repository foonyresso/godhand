# Development stages

This folder is the **build plan**: the order in which the game is made, one file per stage. Stage 1 is written in detail. The next stages are short sketches that get polished one by one as we approach them.

How the other documents fit:
- `../GAME_DESIGN.md` says **what** the game contains.
- `../ROADMAP.md` is the **feature catalogue**. Its numbered stages are called **RM n** here (for example RM 4a = food). Its old "Build order" table is superseded by this file.
- This folder says **in which order and in what slices** we build it.

## How the plan is built

1. **Vertical slices.** Every stage ends with a game you can start and a new thing you can see. No stage is "only infrastructure": even the save system of Stage 2 comes with a visible day/night cycle and a "Continue" button.
2. **Basic first.** A stage builds the simplest honest version of a feature and names what it leaves out and which stage takes it.
3. **Nothing breaks.** Earlier stages keep working. The old arena battle stays as its own menu entry until Stage 15 moves combat onto the map.
4. **Same rules every stage** (from ROADMAP and GAME_DESIGN 15.4):
   - a benchmark with p95 frame time, not only average FPS;
   - saves are versioned, a new field never breaks an old save (from Stage 2);
   - JSON content is validated; unknown ids and types reject the whole file, with a fallback to the bundled copy;
   - repository documents are in English, in-game text is Ukrainian;
   - one stage is a few small PRs, each with a "done when".
5. **Rough -> detailed -> done.** A stage is a sketch until we are about to build it. Then it gets the full form (see `_TEMPLATE.md`, the example is `01-crash-site.md`), optionally merged with other AIs' ideas as in ROADMAP "How we work with stages". It is done when its checks pass.

## Stage list

| # | Stage | The player gets | After | State | Covers (RM) |
|---|---|---|---|---|---|
| **A. The first days** | | | | | |
| 1 | [Crash site](01-crash-site.md) | A real map; two survivors crash-land and build a campfire and the first hut on their own | none | **built, phone checks pending** | 1, 3 and 4 and 5 (thin slices) |
| 2 | [Clock and memory](02-clock-and-memory.md) | Days and nights; the run is saved and can be continued; updates stop killing runs | 1 | **built, phone checks pending** | 3 (save), 3a (day/night), 19 (save) |
| 3 | [Hunger and sleep](03-hunger-and-sleep.md) | Stakes: berries, rations, sleep, death, game over | 2 | **built, phone checks pending** | 3, 4a (first steps) |
| **B. A living settlement** | | | | | |
| 4 | [Family and homes](04-family-and-homes.md) | Children, ageing, housing limits; the Book of births | 3 | **built, phone checks pending** | 7 |
| 5 | [Planner and storage](05-planner-and-storage.md) | The settlement picks what to build; real storage and hauling; "why" panel | 4 | **in progress: planner v1 and storage shed built** | 4, 5 |
| 6 | [New world](06-new-world.md) | A start screen: size, seed, richness, presets, preview | 5 | rough | 1 (sizes), 2, 2b |
| **C. The year and the god** | | | | | |
| 7 | [Seasons and weather](07-seasons-and-weather.md) | Four seasons, weather, cold and firewood | 2, 3 | rough | 3a, 18 (cold) |
| 8 | [Fields and food stock](08-fields-and-food-stock.md) | Hunting, fields, food days, spoilage | 5, 7 | rough | 4a |
| 9 | [God's hand](09-gods-hand.md) | Faith points, first powers, the problem finder | 5, 8 | rough | 17 (v1) |
| 10 | [Events and chronicle](10-events-and-chronicle.md) | A storyteller and a readable history | 7, 9 | rough | 17a, 17b (core), 19 (chronicle) |
| **D. A bigger world** | | | | | |
| 11 | [Roads and crowds](11-roads-and-crowds.md) | Trails and roads; hundreds of people at full speed | 4, 5 | rough | 6, 1 (1h), 18b (base) |
| 12 | [People as individuals](12-people-as-individuals.md) | Person card, skills, traits, family tree, start variants | 4, 11 | rough | 8, 8b (part), 9 (skills) |
| 13 | [Ores and crafting](13-ores-and-crafting.md) | Ore veins, mines, smelting, tools, items | 5, 12 | rough | 1 (1e), 10 |
| 14 | [Tech tree and stars](14-tech-and-stars.md) | The radial tree (rings 1-3), 0-3 star buildings | 12, 13 | rough | 11 |
| **E. Dangers** | | | | | |
| 15 | [Monsters and loot](15-monsters-and-loot.md) | Lairs, wild monsters, health, loot; combat on the map | 10, 13 | rough | 12 |
| 16 | [Defence and raids](16-defence-and-raids.md) | Militia, walls, raids from the map edge | 14, 15 | rough | 13, 14 (late), 16 |
| **F. Reach for the stars** | | | | | |
| 17 | [Many settlements](17-many-settlements.md) | Colonies, a ruler, simulation levels of detail | 11, 16 | rough | 9 (ruler), 15, 18b |
| 18 | [Magic](18-magic.md) | The discovery of magic; the Arcane branch; mages | 14, 15 | rough | (design 16.1, 16.3) |
| 19 | [Space and the ending](19-space-and-ending.md) | Rockets, leaving the planet, an end screen | 14, 17, 18 | rough | (design 16.1, 12) |
| **G. Finish** | | | | | |
| 20 | [Unlocks and polish](20-unlocks-and-polish.md) | Achievements, secret content, big maps, sound, balance | 19 | rough | 18b, 19, 19b, 20, 20b |

Stages 11 to 14 are fairly independent and can swap places. Stage 6 can move anywhere after Stage 5. Stages 7 and 8 can swap if food is judged more urgent than seasons.

## Where each ROADMAP stage went

| RM stage | Where |
|---|---|
| 1 Big map and resources | Stage 1 (map, trees, boulders); 1e ore veins to Stage 13; 1h chunk graph to Stage 11 |
| 2 New world screen, 2b worlds and conditions | Stage 6 (conditions arrive with the stages that own the rules) |
| 3 Two people | Stage 1 (thin), Stage 2 (save), Stage 3 (needs) |
| 3a Day/night, seasons, weather | Stage 2 (day/night), Stage 7 |
| 4 Gathering and storage | Stage 1 (thin), Stage 5 |
| 4a Food | Stage 3 (berries), Stage 8 |
| 5 Building and planner | Stage 1 (first hut), Stage 4 (more huts), Stage 5 |
| 6 Roads | Stage 11 |
| 7 Family and children | Stage 4 |
| 8 Person card and family tree, 8b traits | Stage 12 (relations and wishes: backlog) |
| 9 Classes and crafts | Stage 12 (skills), Stage 13 (crafts), Stage 17 (ruler and elite) |
| 10 Mines and ores | Stage 13 |
| 11 Tech | Stage 14 |
| 12 Monsters | Stage 15 |
| 13 Defence | Stage 16 |
| 14 Heroes | Stage 16 (late step) or backlog |
| 14b Districts, services, budget | backlog (after Stage 17) |
| 15 New settlements | Stage 17 |
| 16 Other kingdoms | replaced by raids and abstract factions (GAME_DESIGN 16.8): Stage 16 |
| 17 Faith and powers | Stage 9 (v1), more in later stages |
| 17a Random events, 17b storyteller | Stage 10 (rumours, auto-camera: backlog) |
| 18 Survival (cold, disease) | Stage 7 (cold), disease: backlog with health from Stage 15 |
| 18b LOD | Stage 11 (base), Stage 17, Stage 20 |
| 19 Saves, chronicle, minimap | Stage 2, Stage 10, Stage 20 |
| 19b Achievements, 20 Polish, 20b ads and skins | Stage 20 |

## Backlog (not placed yet)

Fog of war and exploration (GAME_DESIGN 2.4) · disease and medicine · heroes (if not in Stage 16) · districts, services and budget (5.7) · relationships, life wishes, talents (4.7) · livestock and the rest of Stage 8b · repair and decay (15.2) · bridges and fords (15.2) · rumours, prophecies, legends and the auto-camera (8a.8) · terrain editing powers · additional biomes and map types · extra races (after Stage 16, per GAME_DESIGN 13).

## Decisions for the author

Defaults are already written into the stage files, so nothing blocks Stage 1. Change any of them and the plan follows.

| # | Question | Default | Where |
|---|---|---|---|
| 1 | Is faith (the god role) allowed to move up to Stage 9, ahead of the old order where it came near the end? | yes, so the player has a real role as soon as the settlement can fail | Stage 9 |
| 2 | Day length. The 8 s day in GAME_DESIGN 15.3 does not fit a 20-tile walk of 10 s. | decide in Stage 2 with Stage 1 timings; proposal 60 s per day at x1 | Stage 2 |
| 3 | Keep the old arena battle as a menu entry? | yes, until Stage 15 | Stage 1 |
| 4 | Does the player choose the landing site (16.1) in Stage 1? | yes, tap with a "random good place" button | Stage 1 |
| 5 | Is 20 stages the right size, or merge some (for example 7 and 8, 17 and 19)? | keep 20; merge later if a stage turns out thin | this file |
| 6 | The meteor does not hurt people in Stage 1. | yes, until health exists in Stage 15 | Stage 1 |

## Files in this folder

- `01-crash-site.md` to `20-unlocks-and-polish.md` — one file per stage.
- `_TEMPLATE.md` — short form for sketches, full form for detailed stages.
- `feature-briefs/` — detailed feature specs written earlier, kept as sources: `rm03-two-people.md` (used by Stages 2-4) and `rm04a-food.md` (used by Stages 3 and 8). They use the old RM stage numbers.
