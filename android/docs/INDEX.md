# Docs index (start here, then read only what you need)

Big files: never read whole. Line ranges per heading are in `SECTIONS.md`
(`sed -n 'START,ENDp' FILE`). Regenerate after editing: `sh android/docs/make_sections.sh`.
Never read: `BRIEF.md` (generated copy of everything), `answers/*` (raw answers of other AIs).

## Which file for which question

| Question | File | Size |
|---|---|---|
| What is the game, premise, goal | GAME_DESIGN 0, 16.1 | small |
| What is built right now | GAME_DESIGN 1, `stages/README.md` table | small |
| My stage: scope, numbers, steps, checks | `stages/NN-name.md` (only yours) | 2-3 KB each, stage 1 is 24 KB |
| Order of stages, which RM stage went where | `stages/README.md` | 9 KB |
| Feature details of an RM stage | ROADMAP, heading "Етап N" | per heading |
| Balance defaults, performance rules | GAME_DESIGN 15.3, 15.4 | small |
| Open questions of the author | `OPEN_QUESTIONS.md` | 5 KB |
| Layers and rules of the Godot prototype | `ARCHITECTURE.md` (root) | 8 KB |

## GAME_DESIGN.md (807 lines) by topic

| Sections | About |
|---|---|
| 0, 1 | one-paragraph pitch; what already exists |
| 2.1-2.6 | map size, biomes, generator, fog, day/night/seasons/weather, other worlds |
| 3.1-3.5 | resources, sources on map, storage and logistics, production chains, food and farming |
| 4.1-4.7 | births and family, needs, person data, person card, **4.4a skills and levels (1-99, xp curve)**, classes, careers, traits and relations |
| 5.1-5.7 | town centre, how settlement chooses what to build (core), building catalogue, roads, defence, many settlements, city planning |
| 6.1-6.4 | eras, tech tree, culture and religion, laws |
| 7.1-7.6 | monsters, lairs, behaviour, human war, diplomacy, bosses and threats |
| 8, 8a | faith, faith points, cataclysms, other powers; ideas for a meaningful player role |
| 9 | interface |
| 10 | tech and performance limits |
| 11-14 | inspirations, end conditions, open questions, rejected ideas |
| 15.1-15.5 | round 3 decisions: gaps, accepted ideas, **balance defaults (15.3)**, **performance rules (15.4)** |
| 16.1-16.13 | round 4 author decisions: premise, start variants, radial tech tree, stars, warrior lines, NPC tasks, loot, raids, achievements, monetization, saves, player role |

## ROADMAP.md (579 lines)

Feature catalogue ("RM n"). Its own build order is superseded by `stages/README.md`.
Find the heading "Етап N" in `SECTIONS.md`. Lines 1-110: how we work and index. Last section: risks.

## Stages (`stages/`)

One file per stage, 20 stages, table with dependencies and state in `stages/README.md` (lines 1-60).
Read in this order for a stage task: stage file, then the GAME_DESIGN sections it cites.
Stage 1 is the only detailed one; use `SECTIONS.md` to read its parts (data, tech approach, steps, risks).
Template for a new detailed stage: `stages/_TEMPLATE.md`.

## Where code lives

Android (`android/`), Kotlin. Rules about shell vs game: root `CLAUDE.md`.

| Need | Files |
|---|---|
| Shell (rarely touched, needs APK) | `app/` (MainActivity, Updater, CodeLoader), `api/Api.kt` |
| Game entry, screens | `game/.../GameEntryImpl.kt`, `Screen.kt`, `ArenaScreen.kt` (old arena), `ui/PlayScreen.kt` (new game) |
| Simulation (no Android code) | `game/.../game/GameSim.kt` (main loop, people), `People.kt`, `Skills.kt` (skill xp curve), `Pathfinder.kt`, `SimClock.kt`, `SimRng.kt` |
| Family: births, ageing, housing, Book of births | `game/.../game/GameSim.kt` (heading "family"), `People.kt` (birthDay, fatherId, motherId), `content/PeopleConfig.kt` (`FamilyConfig`, `people.json` key `family`), save section `SEC_FAMILY`; `Kinship.kt` (kin names, tree), `ui/PersonCard.kt` (tree view) |
| Calendar, day/night light | `game/.../game/WorldCalendar.kt`, `DayLight.kt`, `content/CalendarConfig.kt` (`world.json` key `calendar`) |
| Save and continue | `game/.../game/save/` (`SaveFormat.kt` file container, `RunSnapshot.kt` sections, `SaveStore.kt` disk); menu logic in `GameView.kt` |
| Map and generation | `game/GameMap.kt`, `WorldGen.kt`, `Noise.kt`, `Landing.kt` (crash site choice), `GroundBake.kt` |
| Buildings and planner (rules in JSON) | `game/Buildings.kt`, `content/BuildingsConfig.kt`, `content/buildings.json` (`planner` key), `GameSim.plannerTick` |
| Rendering | `render/` (MapRenderer, WorldView, Camera, WorldAtlas, SlotLru), `Sprites.kt` |
| UI | `ui/` (Hud, PersonCard, StockWindow, UiStyle, CameraGestures) |
| Content (JSON, hot-updated) | `android/content/*.json`, loaders in `game/.../content/` |
| Tests (run in CI) | `game/src/test/` (MapTest, PathTest, SimTest, SaveTest, CameraTest, RenderLogicTest) |
| CI | `.github/workflows/android.yml` |

Godot prototype (repo root: `core/ sim/ view/ ui/ tools/ powers/ content/ world/`): see `ARCHITECTURE.md`
(headings: layers, module map, how to add a unit/power/mechanic). Each folder has a short `README.md`.
Do not extend it; Android is the main line.
