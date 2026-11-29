# Stage 9. God's hand

Status: rough · Depends on: stage 5, stage 8 · Sources: GAME_DESIGN 8, 8a, 15.1, 15.3, 16.12; RM 17; OPEN_QUESTIONS B (6-9)

## Goal
The player gets a real role: be the god who finds where the settlement struggles and helps exactly there. Faith points trickle in slowly and are spent on a few powers. A "problem finder" overlay shows food, housing and (later) danger, so helping the right spot is a skill.

This stage moves faith **earlier** than the old build order (which had it near the end). Reason: before this stage the player only watches. Once settlements can fail in visible ways (hunger, cold, no housing), the player's role can be tested, and every later stage can be play-tested as a game. See the decision list in `README.md`.

## Starts from
Stage 8: food days, housing, planner and storage, seasons. The meteor exists as a free toy since Stage 1.

## Scope
**In:**
- **Faith points** per settlement counter set (`faithSum`, `population`, `templeBoost`, `panic`), updated by a once-a-day tick with the formula in GAME_DESIGN 15.3. Per-person faith changes only on events, never every frame (8.2).
- **Powers v1** (price table in 15.3): small sign, heal one person, rain on the land, create a tree or berry bush, small meteor. The Stage 1 meteor now costs points.
- **Problem finder overlay v1:** indicators for food days and housing; a targeted help on a real problem gets an efficiency bonus (16.12). Panic bonus is capped at 0.5 and player-made crises give no full panic (15.1).
- Modes: **Sandbox** (powers are free, for testing) and normal. "Silent god" (no powers) can be a toggle.
- HUD: points counter and a power bar.
- First faith building is optional: a small shrine that raises `templeBoost`.

**Out:** prophets and visions, faith by individual, religion splits, terrain editing (all Stage 20 or backlog), indicators for sickness, defence and morale (they appear with their own stages).

## Technical notes
- Cost is O(number of settlements) per tick plus O(1) per event. No loops over people.
- Powers are data: id, price, area, effect type (known types only, validated). New effects need code.
- This stage is the best moment for a short play-test: is "find the weak spot" fun? OPEN_QUESTIONS B6-B9 should be answered from real play, not on paper.

## Done when
- After a disaster you see a prayer spike and then a decay.
- Healing the one starving person is clearly better than a random power.
- Frame time and sim time do not change with 500 people.

## Open questions
1. What does the player do minute to minute besides this? (OPEN_QUESTIONS 6) -> small free prayers and storytelling tools; revisit after the first play-test.
2. Is the targeted-help bonus x2 or a price cut? (8) -> a price cut of 30 %, easier to explain.
3. Should faith move even earlier (right after Stage 5)? -> no; before food and seasons the settlement has no real problems to point at.

## Sources
GAME_DESIGN 8, 8a, 15.1, 15.3, 16.12; RM 17; OPEN_QUESTIONS 6-9.
