# Stage 4a. Food, fields, livestock

> **Feature brief kept as a source** (ROADMAP stage RM 4a). It is used by development stages 3 and 8 (see `../README.md`). It uses the old RM stage numbers: "stage 3a", "stage 4" and similar here mean RM numbers, not development stages.

Status: not started · Depends on: stage 3a (seasons), stage 4 (storage) · Source: GPT-6 round 3 (detailed spec), Gemini (game migration)

## 1. Short description
People first gather berries and hunt, then put up small fields, harvest grain and store it. Later: mill, bakery, pens, smokehouse and drying rack. The top bar shows stock in **days** of food, not only a number.

## 2. Detailed spec
**Rules**
- Unit: **ration**. Adult 1/day, child 0.5, pregnancy +0.2.
- `foodDays = totalRations / dailyDemand` is the main planner indicator. Planner looks for a new food source below 20 days; emergency mode below 7 days (pauses optional buildings, moves workers to food); above 45 days workers may return to other jobs.
- Field 4x4 tiles gives ~48 rations in a normal season (yield factor 0.5-1.5 by fertility and weather).
- Season cycle: sow in spring, grow spring/summer, harvest early autumn, then the field is free.
- First crops: wheat, vegetables (more crops later via JSON only if the crop type is known to code).
- Livestock counted as groups on a pasture; first version: chickens and goats; cows and horses need a feed-balance check.
- Water for fields: only a check that a water source or well is within radius. No carried water.
- Game migration (Gemini): in summer game spreads, in winter it gathers near southern slopes or settlement fires.

**Data (JSON)**
```json
{
  "foodBalance": {"adultRationPerDay": 1.0, "childRationPerDay": 0.5, "pregnancyExtraPerDay": 0.2,
                  "planningReserveDays": 20, "emergencyReserveDays": 7},
  "crops": [
    {"id": "wheat", "sowSeason": "spring", "harvestSeason": "autumn", "baseYieldPerTile": 3.0, "growthDays": 14, "waterRequired": true},
    {"id": "vegetables", "sowSeason": "spring", "harvestSeason": "summer", "baseYieldPerTile": 2.0, "growthDays": 10, "waterRequired": true}
  ],
  "spoilagePerDay": {"berries": 0.02, "fresh_meat": 0.015, "bread": 0.002, "grain": 0.0005, "smoked_food": 0.0005}
}
```

**Simulation**
1. Storage keeps counters per food type and a short list of batches (amount, spoilage day), max 16 batches per type, merging equal days.
2. Once per game day the settlement computes demand and takes it from the oldest usable batch.
3. A field is one record; once per day it advances `growthProgress`. On harvest day: `area * baseYield * fertility * weatherFactor`, added as one batch.
4. Cold storage halves spoilage; smokehouse and drying rack move food to the long-term category (cost fuel and worker time).

**Performance:** one record per field, daily updates in slices by chunk/settlement, livestock as group counters with a few visible representatives, all coefficients in JSON.

**Steps:** (1) aggregate consumption and `foodDays` without fields; (2) berries and hunting with limited regrowing stock; (3) fields, one crop, seasonal timer; (4) batches and spoilage; (5) second crop, smokehouse, drying rack; (6) livestock groups and feed; (7) planner emergency priority.

**How to check**
- 2 adults with 20 rations live 10 days without a field.
- One 4x4 field gives ~48 rations normally; drought lowers it but never to a random zero.
- Grain keeps longer than berries and fresh meat.
- A 20-person settlement expands its fields itself when `foodDays` < 20.
- Harvesting 1000 fields causes no visible frame-time spike.
- With 5000 people food cost depends on number of settlements and aggregate counters, not on a per-person pass each frame.

## 3. Author ideas
- (add here)

## 4. Open questions
1. Hunting can exhaust game: regrowth rate per biome -> table in the biome JSON.

## 5. Merge summary
GPT-6: full spec above. Gemini: seasonal game migration.
