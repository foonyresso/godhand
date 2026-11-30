# Stage 2. Clock and memory

Status: built, phone checks pending · Depends on: stage 1 · Sources: GAME_DESIGN 2.5, 10, 15.3, 15.4, 16.11; RM 3 (fixed step, save), RM 3a (day and night), RM 19 (save)

## Goal
The world gets a calendar and a memory. Days pass with a smooth day/night look, and the run survives closing the app: the game saves itself and the menu offers "Continue". After this stage an app update no longer destroys a run.

## Starts from
Stage 1: fixed-step simulation, map, two survivors, campfire, hut. Time is only sim seconds. The updater waits for the menu before installing.

## Scope
**In:**
- One world calendar: day, hour, year. A "Day N" label and a clock in the HUD. Season names exist only as a counter; their look is Stage 7.
- Day/night: a smooth tint over the whole frame and a warm glow around the campfire at night. People keep working at night until Stage 3 gives them sleep.
- Save and continue (GAME_DESIGN 16.11: saves are a pause, no offline simulation): autosave when the app goes to background or exits and every few game days; a "Continue" menu entry; one slot.
- Save format: binary snapshot with a header (magic, **format version**, seed, sim time, section table). The map is stored as its layers (about 0.4 MB, compressed), not regenerated, so meteor craters and cut trees survive. Every later stage adds its own section with its own version byte.
- Safe updates: the updater autosaves, then installs (replaces the Stage 1 "wait for the menu" rule).
- Developer tools in the debug panel: set time speed to x20 and x50, jump to the next morning.

**Out:** several slots, cloud saves, save migration between versions (Stage 20), seasons that change visuals (Stage 7).

## Technical notes
- Saving must not stall a frame: write from a snapshot taken at the end of a sim step, on a worker thread, to a temporary file and rename it over the old save.
- A state hash (already used by determinism test A6) is also used to test that "save, load, run 1000 steps" equals "run 1000 steps".
- The save keeps each person's skill xp (`skillXp` per person and skill slot) and recomputes levels from it with the curve in `people.json`, so a later change of the curve never leaves a level that disagrees with its xp (GAME_DESIGN 4.4a).
- Loading a save with a **newer** format version than the app understands is refused with a clear message, never half-loaded.
- Day/night is a draw-time overlay or `ColorMatrixColorFilter`; never rebuild bitmaps (GAME_DESIGN 15.4).

## Done when
- Swiping the app away mid-game and tapping Continue restores the same world and the survivors carry on.
- The day/night cycle is visible and costs under 1 ms per frame.
- An update that arrives during play installs after an autosave and the run is still there.
- A deliberately corrupted or too-new save is refused without a crash.

## As built
- Calendar: `game/WorldCalendar.kt` over `GameSim.worldSeconds` (a Double). Config: `world.json` key `calendar` (optional, validated): `dayLength` 60 s (default, see below), 28 days a year, start hour 8, autosave every 3 days, key colours of the day light. HUD shows "День N · HH:MM" (year after the first).
- Day/night: `game/DayLight.kt` gives the tint colour for an hour; `PlayScreen.drawLight` multiplies the frame once (skipped by day) and adds a warm glow around finished campfires at night.
- Save: `game/save/` (`SaveFormat` container with magic, format version, per-section version, crc and deflate; `RunSnapshot` writes and reads the sections META, MAP, PEOPLE, BUILDINGS, VIEW; `SaveStore` writes a temp file and renames it). One slot, `files/saves/run.ghs`. A copy of the data is taken between two sim steps; background saves are packed and written on a worker thread, saves on pause, exit and leaving to the menu are synchronous.
- Menu: "Продовжити" shows when a run lives in memory or a save exists; a corrupt or too-new save is refused with a message and kept. "Нова гра" asks to tap twice when something would be erased; the old save is replaced at landing.
- Updates: the game says it is safe to install while playing, after it saved. A marker file makes the next start return into the run when the versions changed (an update really happened). Nothing in the shell changed.
- Debug panel: x20, x50, "До ранку" (runs fast to 06:00).
- Tests: `SaveTest` (save, load, 1000 more steps equals running on, at four moments; damaged, cut, too-new and unknown sections), `CalendarTest`.

## Open questions
1. **Day length (decided for now: 60 s, in `world.json`, change one number).** GAME_DESIGN 15.3 sets one game day to 8 s at x1 (a year of 28 days = 224 s). In Stage 1 a 20-tile walk already takes 10 s, which is more than one such day, and a gather trip is about 16-20 s, so a person could only do about half a trip per day. -> Decide here with data from the Stage 1 debug panel (average trip time). Proposed default: **60 s per day at x1**, year of 28 days = 28 min at x1, about 5.6 min at x5; generations are watched at x20. The author's call; the 8 s value needs an explicit confirmation or change.
2. Autosave interval -> every 3 game days and on pause or exit (OPEN_QUESTIONS 29).
3. Is there a "new game overwrites the save" warning? -> yes, one confirmation.

## Sources
GAME_DESIGN 2.5, 10 (table "Timings", "Saves"), 15.3, 15.4, 16.11; RM 3, RM 3a, RM 19; OPEN_QUESTIONS 28, 29, 31.
