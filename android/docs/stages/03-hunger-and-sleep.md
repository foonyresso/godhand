# Stage 3. Hunger and sleep

Status: built (phone checks pending). Simplifications: needs update every step for the 2 survivors (no 16-bucket layout yet); sleepers lie next to the hut or campfire (slots not limited); bushes grow back after 5-7 days; runs saved before Stage 3 have no hunger; the 20-seed CI balance report is not written yet · Depends on: stage 1, stage 2 · Sources: GAME_DESIGN 3.5 (step 1), 4.2, 15.1, 15.3, 16.1; RM 3, RM 4a (first steps); feature brief `feature-briefs/rm03-two-people.md`

## Goal
The survivors can now fail. They get hungry and tired, so the first days have stakes: find berries, eat, sleep near the fire, and do not starve. If both die, the run ends with a short summary. The first minutes stay quiet; the tension is small and readable.

## Starts from
Stage 2: calendar, day/night, saves. The hut exists but is only decoration.

## Scope
**In:**
- Two needs per person: **food** and **tiredness** (simple bars, no mood system).
- Food: starting stock 20 rations (GAME_DESIGN 15.3), adults eat 1 ration per day. New map object **berry bush**: 3 rations, regrows in 5-7 days, found like trees through the chunk counters. Eating comes from the stock; gathering berries is a new job.
- Sleep: at night people walk to the hut (2 slots) or, without a hut, sleep by the campfire. Tiredness drives it; the clock only makes night the usual time.
- Weakness and death: at zero food, work speed drops; death after about 6 days at zero (rough default from the RM 3 brief). A "survive 10 days" goal shows in the goals panel.
- Game over: if both are dead, a plain summary screen (days survived, buildings built) and "New game".
- Planner tick gains a priority: eat when hungry, sleep when tired, then work.

**Out:** families, hunting, fields, spoilage, health, illness (later), mood, protected start period (open question).

## Technical notes
- Needs are two float arrays updated in the 0.5 s planner tick for people near the camera and in bulk steps for the rest; build the bucket idea (16 groups) in the data layout now even if only 2 people exist.
- Food is a settlement counter plus a per-person bar. No per-ration objects.
- The Stage 1 `reservedBy` layer already covers berry bushes.
- A map seed with no bushes within reach must end in a clear "starving" state, not a hang. Add one fixed test seed for this.
- The old RM 3 feature brief has the state list (idle, go to food, eat, sleep, carry) and a step list; use it when this stage becomes detailed.

## Done when
- Two survivors live 10 game days on 20 rations plus berries, sleep at night, and the HUD explains what each one is doing.
- On the no-bush test seed they starve and the game over screen appears.
- A headless balance run over 20 fixed seeds prints how many days the pair survives (a report in CI, not a pass/fail gate yet), so the berry and ration numbers can be tuned with data.

## Open questions
1. Safety net for two-person starts (OPEN_QUESTIONS 10) -> none in Hardcore; later variants get a short protected period.
2. Does a person weaken first or die at once? -> weakens first, dies after about 6 days at zero (feature brief).

## Sources
GAME_DESIGN 3.5, 4.2, 15.1, 15.3; RM 3, RM 4a; `feature-briefs/rm03-two-people.md`.
