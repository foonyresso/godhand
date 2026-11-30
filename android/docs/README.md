# GodHand docs

**Language rule:** all repository documents are written in **English** (saves tokens). In-game text (UI, names, chronicle) is **Ukrainian**. Older documents (`GAME_DESIGN.md`, `ROADMAP.md` sections) are still Ukrainian and are translated gradually; new text is English.

| File | What |
|---|---|
| `INDEX.md` | **start here**: which file answers what, topic map of big docs, where code lives |
| `SECTIONS.md` | generated heading to line-range map of big docs (`make_sections.sh`) |
| `GAME_DESIGN.md` | what the game contains; section 15 holds round 3 decisions and balance |
| `ROADMAP.md` | the feature catalogue ("RM n" stages); its old build order is superseded |
| `stages/` | **the build plan**: `README.md` is the index, one file per development stage (Stage 1 in detail), template inside |
| `answers/` | raw answers of other AIs: `ANSWER_<model>_round<N>.md` |
| `BRIEF.md` | generated brief for other AIs (`sh make_brief.sh <round>`) |
