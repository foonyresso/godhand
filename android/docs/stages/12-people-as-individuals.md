# Stage 12. People as individuals

Status: rough · Depends on: stage 4, stage 11 · Sources: GAME_DESIGN 4.2-4.7, 16.2; RM 8, RM 8b, RM 9 (skills)

## Goal
Settlers become distinct people. Tapping one opens a card with age, mood, skills, traits and a family tree. Different people behave differently, and the start variants with more survivors (Normal, Easy) become possible because each survivor is unique.

## Starts from
Stage 4 Book of births and families, Stage 11 scale.

## Scope
**Already in (pulled forward from the Stage 1 UI fix):** the person card opens on a tap on a person (name, sex, age, task, why, state, carried goods, two traits, three skills as levels 1-99 with xp and a progress bar), and the activity list is gone. Skill levels are earned by doing the matching action and give a soft work-speed bonus (GAME_DESIGN 4.4a); traits are shown but do not change work yet. `ui/PersonCard.kt`, `game/PersonInfo.kt`.

**In:**
- **Person card** by tap at a zoom threshold: name, sex, age, what they do now and why, mood, needs.
- **More skills** on the existing level and xp mechanism (GAME_DESIGN 4.4a): foraging, hunting and others are new entries in `people.json` plus one `addXp` call each. Levels start to matter more here (job choice, talents); until then the speed bonus stays soft.
- **Traits:** 2-3 per person stored as a bit mask (hardworking, lazy, brave, greedy, kind, devout, sceptic). They shift job choice, reaction to crises and faith (coefficients only).
- **Family tree** view: parents, grandparents, children, spouse; nodes are clickable; dead people included; 4 generations deep by default.
- **Job priority table** (RimWorld style) per settlement, with per-person override.
- **Start variants:** Normal (4-6 survivors), Easy (8-10), Custom (2-10) from 16.2, with a few starting skills and one "known" tech per survivor (the tech itself arrives in Stage 14).
- Short biography lines from the chronicle.

**Out (kept for 12b):** life wishes, relationships (4-6 strongest per person), talents, learning from parents, breakdowns, "hero story" camera, crime and free-will wanderers (RM 8b and 4.7).

## Technical notes
- The card draws with `Canvas`, no new libraries. It reads from SoA arrays and the Book of births, so it costs nothing while closed.
- Biography keeps the last 8 ordinary events plus a list of important ones (15.4).
- Memory per person must stay flat: traits are a bit mask, skills a few bytes.

## Done when
- Any person can be opened; the tree is correct for at least 3 generations.
- A hardworking settler out-gathers a lazy one in a headless test.
- Normal and Easy starts give mixed crews who play differently.

## Open questions
1. Traits list and numbers -> small first set above; extend by JSON.
2. How is a person selected in a crowd? -> nearest to the tap within a radius, only above a zoom threshold.

## Sources
GAME_DESIGN 4.2-4.7, 10, 15.4, 16.2; RM 8, 8b, 9.
