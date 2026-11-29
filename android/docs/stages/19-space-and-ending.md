# Stage 19. Space and the ending

Status: rough · Depends on: stage 14, stage 17, stage 18 · Sources: GAME_DESIGN 12, 16.1, 16.3; OPEN_QUESTIONS A (1, 2, 5)

## Goal
A run can be won. The Exploration and Space branch leads from primitive rockets toward better ships, and the settlers can leave the planet. The ending shows a history summary. It gives the whole game its long arc: survive, develop, leave.

## Starts from
Stage 17 settlements and rulers, Stage 14 tech, Stage 18 magic and hybrids. All earlier branches have enough content for a long run.

## Scope
**In:**
- **Space branch**, first three rings only: a primitive rocket, a better ship, the sketch of a hyperdrive tier (the far end is not designed now).
- **Shipyard and launch:** a late building, expensive in materials and settlers' time; a launch event and countdown.
- **Crew choice:** who boards and who stays (OPEN_QUESTIONS 2); in the first version the settlement picks by simple rules and shows the selection.
- **End screen:** history summary (years, births, deaths, famous people, disasters) and an option to continue as a sandbox (OPEN_QUESTIONS 1).
- **Developer fast-forward:** debug tools to unlock tech, spawn people and set time speed so the ending can be tested without a 6-10 hour run (OPEN_QUESTIONS 5).

**Out:** a full design of later ships, orbital play, other planets, endings beyond the first rocket.

## Technical notes
- The run length target (6-10 real hours at x5, OPEN_QUESTIONS 5) is tuned by headless simulation, not by guessing.
- Ending data (summary) is read from the chronicle and the Book of births; nothing new to simulate.

## Done when
- With the debug fast-forward, a run reaches the launch and shows the ending.
- A normal run's pace is measured and compared to the 6-10 hour target.

## Open questions
1. Does the run end at the last ship or continue (OPEN_QUESTIONS 1)? -> end screen first, then optional sandbox.
2. Can the player lose the chance to leave (all dead, ship destroyed)? -> yes; game over rules from Stage 3.

## Sources
GAME_DESIGN 12, 16.1, 16.3; OPEN_QUESTIONS 1, 2, 5.
