# Stage 4. Family and homes

Status: built (phone checks pending) · Depends on: stage 3 · Sources: GAME_DESIGN 4.1, 4.3, 15.1, 15.3; RM 7

## Goal
The founders become a family. The couple has children, children grow up, old people die. The population grows only as far as housing and food allow, so the settlement now has a reason to build more than one hut.

## Starts from
Stage 3: needs, berries, sleep in the hut, death and game over.

## Scope
**In:**
- The founding man and woman are a pair from the start (no matchmaking yet).
- Pregnancy (about 0.2 year), birth, child, adult at 3 years, old age from about 9 years with slowly falling work ability, natural death (numbers from GAME_DESIGN 15.3, to be rechecked).
- Housing rule from 15.1: a `housingSlots` place is reserved for the whole pregnancy; no new pregnancy if the birth would overflow housing; a new pregnancy also needs food for at least 14 days.
- Children eat half a ration, do not work, and play near the fire (a simple wander).
- A tiny rule-based builder: "when housing is full and wood and stone are in stock, build another hut". It is the seed of the Stage 5 planner and is replaced by it.
- **Book of births**: dense arrays `fatherId`, `motherId`, `birthDay`, `deathDay`, `sex`, `nameIndex`, with a permanent person id kept separate from the array slot (GAME_DESIGN 15.4).
- Looks: skin and hair are inherited from the parents with a small chance of change; child sprites are smaller.
- HUD: population, and houses with free slots.

**Out:** pair formation among many people, relations, traits and talents (Stage 12), family tree view (Stage 12), skills, schools, inherited stats.

## Technical notes
- Person id vs slot: the id never changes, the slot is reused (`id -> recordIndex` table). Save sections from Stage 2 get a version bump.
- Growth is the first real test of the people SoA at hundreds; keep the planner tick central and cheap.
- Check the doubling time against the numbers in 15.3 before tuning. The RM 7 target ("30-100 people in a few minutes at x5") may not fit a 3-year adulthood and a 0.5-year birth interval.

## Done when
- From two founders the population reaches 12-20 and then stops growing when housing or food runs out.
- The Book of births lists everyone ever born, including the dead, with correct parents.
- Growth never causes a stall or a pregnancy that cannot be housed.

## Open questions
1. Do children inherit appearance only for now? -> yes; stats and talents with Stage 12.
2. Adult children: take a free slot or move out? -> take a free slot, otherwise the builder rule adds a hut.

## Sources
GAME_DESIGN 4.1, 4.3, 10 (Genealogy), 15.1 (housing capacity), 15.3; RM 7.

## As built (decisions made while building)
- All numbers are in `people.json`, key `family` (hot-updated, no new APK): pregnancy 6 days, birth interval 14 days, a child is a child for 24 days, adult age 16, fertile until 45, old age 60 (4% death chance a day, works at 70%), food reserve 14 days for everybody, children eat half, `maxPeople` 120.
- A year is 28 game days, so real years are too slow to watch. A child's age in years is compressed: 0..16 over the 24 childhood days, then one year per calendar year. Founders' birth days are counted back from their age.
- Person id = slot index; nobody is removed, the dead stay as dead. The Book of births is the arrays `birthDay`, `fatherId`, `motherId`, `deathDay` (plus `sex`, `nameIdx`) in `People`; the save has its own section `SEC_FAMILY` (v1). A save without it (before Stage 4) loads, birth days come from ages.
- Pairs: no matchmaking. A fertile woman has a child with the first living adult man who is allowed. With `allowFamilyPairs: true` (the author's decision) any man and woman may have a child, relatives included. Set it to `false` in `people.json` to forbid parent-child and sibling pairs. Relations come with Stage 12.
- Housing: a pregnancy needs a free bed place (living + unborn < beds in finished huts) and `foodReserveDays` of food in stock. The stock food target grows with the family. When beds run out and a woman could still have children, the settlement builds another hut (tiny rule, replaced by the Stage 5 planner).
- Kin names and the family tree (GAME_DESIGN 4.4, moved up from Stage 12 by the author's request): `game/Kinship.kt` names every relative (mother, father, son, daughter, brother, sister, grandparents, grandchildren, uncle, aunt, nephew, niece, cousins, husband, wife) from `fatherId`/`motherId`. The person card lists them; the "Родовід" button opens the tree (ancestors up 4 generations, siblings and husband/wife in the middle row, descendants down 4). A node tap opens that relative, dead ones too.
- Not done here: a list window of the whole Book of births; biography lines ("became the wife of X"); "show more" beyond 4 generations; relations other than family (Stage 12).
