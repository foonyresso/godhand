# Open questions and weak spots

Format: question -> suggested default (change freely). Group = where it matters. Mark answered items with `[x]`.
Phone-specific questions (battery, unit counts on weak devices) are intentionally **not** tracked here.

## A. Story and goal
1. [ ] Does the run end when the last ship leaves, or can the player continue in a sandbox (empty planet, descendants stay)? -> End screen with history summary, then "continue as sandbox" optional.
2. [ ] Do survivors who stay behind matter? Who boards the ship (selection drama)? -> Player/settlement picks crew; the rest remain, adds an emotional end.
3. [ ] How is magic discovered (tech node, event, artifact, monster drop)? -> One scripted event after a research step plus a rare artifact route.
4. [ ] Where do monsters come from in the story (native fauna, magic mutation)? -> Native fauna plus magic mutation after the first discovery.
5. [ ] How long should a full run take (real hours)? Era length and tech cost depend on this. -> Target 6-10 real hours at x5, to be tuned by simulation.

## B. Player role (the biggest open design hole)
6. [ ] Besides the weak-spot helper role, what else does the player do minute to minute? Idle phases with slow faith can feel empty. -> Starting faith pool, small free prayers, camera and storytelling tools, challenge goals.
7. [ ] How is a "problem" detected and displayed (icons, heat map, advisor text)? -> Indicators per settlement (food days, housing, defense, sickness, morale) plus map overlay.
8. [ ] What is the targeted-help bonus (x2 effect? lower cost?) and how to stop abuse by creating problems? -> Reuse the panic cap rules from 15.1.
9. [ ] Does faith depend on a specific person (prophet) or only on settlement counters? -> Counters, prophets are a booster.

## C. Start, difficulty, failure
10. [ ] Hardcore with 2 survivors can fail from one bad event. Safety net or accept? -> Accept in Hardcore; others get a short protected period.
11. [ ] Do survivors always include one man and one woman in every variant? -> Yes for 2-person starts, mixed for larger ones.
12. [ ] What counts as game over (all dead, last settlement lost)? Can the player restart the same seed? -> Yes, same seed restart.

## D. Tech tree and buildings
13. [ ] Final list of radial branches and how many rings? -> 8 branches, 6-8 rings (to be refined ring by ring).
14. [ ] Cross links: how many and how strict (requires both neighbours)? -> AND-requirement for hybrid nodes, few in early rings.
15. [ ] Can knowledge be **lost** (scientists die, library burns)? -> Yes for unwritten knowledge, schools and books protect it.
16. [ ] Era upgrade of all buildings can create a huge task deadlock. Rules? -> Era upgrades are optional per building, planner caps simultaneous upgrades, upgrade benefits listed.
17. [ ] Do old building forms remain usable? -> Yes, with lower efficiency.
18. [ ] Art budget: 8 eras x classes x buildings in code-drawn pixel art. -> Palette swaps and shared silhouettes, new silhouettes only at era steps.

## E. Items, loot, crafting
19. [ ] Equipment slots per person and item quality model (memory)? -> 4 slots (weapon, armor, tool, trinket), quality 0-4, items as ids in a pool.
20. [ ] How do items map to the six combat stats and to civilian skills? -> Items modify stats via simple additive lists in JSON.
21. [ ] Is loot shared (storage) or owned by a person? -> Storage by default, equipment assigned by a rule.

## F. Raids and threats
22. [ ] Raid scaling: by wealth, population or time? How to avoid wiping a passive settlement? -> Storyteller with threat budget and recovery periods; difficulty setting.
23. [ ] Can the player negotiate or bribe raiders? -> Yes, light diplomacy (ransom, tribute) in later stage.
24. [ ] Do abstract factions have recurring identities and memory (grudges)? -> A few persistent factions per world.

## G. Meta progression and monetization
25. [ ] Do unlocks apply to all future runs by default? Do custom seeds and sandbox runs count for achievements? -> Unlocks global; sandbox/custom runs do not count.
26. [ ] Where do rewarded ads fit without breaking balance? -> Small faith bonus or a skip of one waiting timer, max N per day.
27. [ ] Which skins (settler outfits, building looks) and who draws them? -> Palette-based skins from `sprites.json`.

## H. Technical
28. [ ] Save format versioning, migration between versions, size limit? -> Header with version, migration functions per version.
29. [ ] Autosave frequency and stutter-free saving? -> Sliced autosave every few game days and on pause/exit.
30. [ ] Content pack vs shell: which of the new systems (tech tree layout, building forms) need code, which only JSON? -> Layout code in shell; nodes, forms, costs in JSON.
31. [ ] Determinism: same seed and same player actions give the same history? -> Yes, one RNG stream per system.

## I. Still open from older rounds (section 13 of the design)
32. [x] Races: humans only; monsters are separate factions.
33. [x] Several kingdoms: no simulated rival kingdoms; raids and abstract factions instead (16.8).
34. [x] Multiplayer: no.
35. [ ] Do we want day-by-day rewind or only pause and x speed? -> Only pause and speed.
