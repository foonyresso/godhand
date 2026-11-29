# Stage N. Name

Status: rough | detailed | in progress | done · Depends on: stage numbers · Sources: GAME_DESIGN sections, ROADMAP (RM) stages

Every stage is **small and shippable**: after it the game still starts, something new is visible, and earlier stages still work. A stage goes through three states:

- **rough** — the short form below, about one screen of text.
- **detailed** — the full form below (see `01-crash-site.md` for an example). Written when we are about to build the stage; it may be given to other AIs to merge ideas (process in ROADMAP.md, "How we work with stages").
- **done** — acceptance checks passed, statuses updated in `README.md` of this folder.

---

## Short form (rough stages)

Headings, in this order:

1. **Goal** — 2-5 plain sentences: what appears in the game and why now.
2. **Starts from** — what already exists when the stage begins.
3. **Scope** — *In:* the basic version only. *Out:* what is left for later, with the stage that takes it.
4. **Technical notes** — a few lines: what to build on, what is risky, performance rules that matter (GAME_DESIGN 15.4).
5. **Done when** — two or three observable results.
6. **Open questions** — question -> default used unless the author changes it.
7. **Sources** — GAME_DESIGN sections and RM stages this stage draws from.

## Full form (detailed stages)

1. **Goal**
2. **What the game starts from**
3. **What the player sees** — a timeline of one typical run.
4. **Scope** — in scope / out of scope (with the stage that takes each deferred item).
5. **Rules and numbers** — tables; every number is a tunable default that lives in JSON.
6. **Data (JSON)** — files and fields; unknown ids and types are rejected by validation.
7. **Technical approach on the existing engine** — layout, simulation, rendering, performance budget, save-format impact, and which parts are throw-away.
8. **Steps and acceptance checks** — small PRs (a, b, c...) each with a "done when"; group A = automated JVM tests run in CI, group B = checks on the phone.
9. **Risks**
10. **Open questions** — question -> default.
11. **Author ideas** — `- (name) idea`
12. **Merge summary** — filled when several authors' versions are merged.
