# Stage 18. Magic

Status: rough · Depends on: stage 14, stage 15 · Sources: GAME_DESIGN 6.2, 16.1, 16.3, 16.5; OPEN_QUESTIONS A (3-4)

## Goal
The people were purely technological; on this planet they discover magic. A scripted discovery opens the Arcane branch of the tech tree, and "scientific magic" appears through cross links with other branches. Magic and science grow side by side; neither replaces the other.

## Starts from
Stage 14 radial tree with an empty Arcane branch, Stage 15 monsters and loot.

## Scope
**In:**
- **Discovery:** one scripted event after a research step plus a rare artifact route (OPEN_QUESTIONS 3).
- **Arcane ring 1-2** nodes: ritual, a first magic building, mana crystals as a resource, a mage trade.
- **Mana** as a stat and a store; simple spells for mages (a ranged attack, a heal); spell data in JSON with known effect types only.
- **Hybrid nodes** that require two neighbouring branches (for example survival plus arcane), a few in ring 2-3.
- Magical mutation of some monsters (OPEN_QUESTIONS 4) and magic loot.

**Out:** later rings (written when reached), large-scale magical infrastructure, flying fortresses (design idea only), new races.

## Technical notes
- Mana and spells reuse the six-stat model and the combat code of Stage 15.
- Everything magical is data on top of existing systems; the only new code is the spell effect list and the discovery script.

## Done when
- The discovery happens in a normal run and opens the Arcane branch.
- Mage settlers cast spells in a fight, and one hybrid node can be researched.

## Open questions
1. Is magic discovery tied to a time or to a research step? -> a research step, with the artifact as an alternative path.

## Sources
GAME_DESIGN 6.2, 16.1, 16.3, 16.5; OPEN_QUESTIONS 3, 4.
