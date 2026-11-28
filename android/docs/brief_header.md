# Brief for AI reviewers: GodHand (round __ROUND__)

> **IMPORTANT: deliver your answer as a separate downloadable `.md` file named `ANSWER_<model>_round__ROUND__.md` (for example `ANSWER_Gemini_round__ROUND__.md`). Do NOT paste a long answer into the chat.**
> If you cannot create a file, say so in your first line and then give the full text in one Markdown code block.
> **First line of the file:** `Model: <your model> · Round: __ROUND__`.

You help design a **large self-playing strategy sandbox** for Android (Kotlin, 16x16 pixel art, `Canvas`, thousands of units on weak phones).
The player is a god: places one central house, and a settlement of two people grows into a kingdom on its own.
References: WorldBox (main), Warcraft 3, RimWorld, Civilization, Settlers, Black & White, Dwarf Fortress, The Sims, Cities: Skylines, Kenshi.

Below are two documents: the **design** (what the game contains) and the **roadmap** (stages and build order). Some parts are still in Ukrainian; answer in **English**. In-game text will be Ukrainian.

**Context of this round:** ideas from rounds 1-3 are already merged (GAME_DESIGN sections 4.7, 5.7, 7.6, 8a.8, 14, 15). Section 15 holds accepted gaps, balance defaults and performance rules; section 15.5 lists rejected ideas. **Do not repeat them.** Extend, challenge, and find new holes. Do not reopen decisions the author already made (no restrictions on pairs, humans only at first, no multiplayer).

## What we need from you
1. **New ideas** not yet in the documents. For each: 1-3 sentences and the section/stage it belongs to.
2. **Holes and contradictions** in the design, especially in the build order and numbers.
3. **Cheap performance solutions** for 5000+ units, huge maps, genealogy, pathfinding, faith, weather.
4. **Balance:** review the numbers in GAME_DESIGN 15.3 with a quick simulation or reasoning (population growth from 2 people, food, faith income). Say which numbers break.
5. **Detailed specs** of stages that do not have a brief yet (see `stages/`): stage 1, 2, 2b, 3a, 4, 5, 7. Use the structure: player view, rules and numbers, JSON data, simulation, performance, steps, how to check.
6. **Answers to open questions** in GAME_DESIGN section 13 that are still open.

## Answer format
Markdown file. Headings: `## New ideas`, `## Holes`, `## Performance`, `## Balance`, `## Build order`, `## Answers`, `## Detail: Stage N`.
Short sentences, no filler.

## Constraints that must hold
- People live on their own; the player has minimal influence (faith, signs, cataclysms).
- Thousands of units: arrays, sliced updates, aggregated counters instead of per-person math.
- Balance and content in validated JSON (updates without a new APK); code changes rarely.
- No extra libraries, drawing through `Canvas`.
