package com.godhand.android.game

import com.godhand.android.content.BuildingsConfig
import com.godhand.android.content.Condition
import com.godhand.android.content.PeopleConfig
import com.godhand.android.content.PlannerRule
import com.godhand.android.content.WorldConfig

/**
 * The simulation of one run. Pure Kotlin, fixed step, deterministic for a given seed.
 * Step 1e: survivors, movement along A* paths, wandering. Gathering and building arrive in 1f and 1g.
 */
class GameSim(
    val map: GameMap, val world: WorldConfig, val pcfg: PeopleConfig, val bcfg: BuildingsConfig,
    val path: PathService = Pathfinder(map),
) {
    val rng = SimRng(map.seed xor 0x5DEECE66DL)
    val people = People()
    val buildings = Buildings()
    val stock = IntArray(KIND_COUNT)       // index = KIND_*
    val gathered = IntArray(KIND_COUNT)    // everything ever taken out of nodes
    val spent = IntArray(KIND_COUNT)       // everything paid for buildings
    var time = 0f
    /** Seconds of play at x1 since the start: the world clock (a Double, long runs keep their precision). */
    var worldSeconds = 0.0; internal set
    val calendar = WorldCalendar(world.calendar)
    val day get() = calendar.day(worldSeconds)
    internal var plannerAcc = 0f
    private val scratchPath = IntArray(PATH_CAP)
    /** Own stream for looks of people (age, traits, skills): the main stream stays as before, seeds keep their maps. */
    internal val charRng = SimRng(map.seed xor 0x2545F4914F6CDD1DL)

    /** Things the UI should announce (toasts). Drained by the UI. */
    val events = ArrayList<Int>()
    /** Skill level-ups waiting for the UI (toasts), packed as `person shl 16 or (skill shl 8) or newLevel`. Drained by the UI. */
    val levelUps = ArrayList<Int>()
    /** Experience curve of skills, built from people.json. */
    val curve = SkillCurve(pcfg.skills)
    var stage1Done = false; internal set

    // ---- family (Stage 4) ----
    /** Births, ageing and housing growth. Off only in tests that need a fixed pair. */
    var familyOn = true
    internal val famRng = SimRng(map.seed xor 0x7F4A7C15L)
    internal var lastFamilyDay = 0
    val fam get() = pcfg.family

    // ---- needs (Stage 3) ----
    /** False for a run loaded from a save made before Stage 3: nobody gets hungry in a run that has no berries. */
    var needsOn = true; internal set
    /** Everybody is dead: the run is over, the sim stops. */
    var gameOver = false; internal set
    /** Day on which the game ended (for the summary). */
    var overDay = 0; internal set
    /** Rations eaten so far (food in stock + carried + eaten = start + gathered). */
    var eaten = 0; internal set
    /** The "survive N days" goal was reached (announced once). */
    var survivedGoal = false; internal set
    /** Bushes that were emptied and grow back: tile, the object type to restore, world second of the harvest. */
    internal val regrowTile = IntArray(REGROW_CAP)
    internal val regrowType = ByteArray(REGROW_CAP)
    internal val regrowAt = DoubleArray(REGROW_CAP)
    internal var regrowCount = 0
    internal val needRng = SimRng(map.seed xor 0x1B873593L)
    private var night = false
    /** Gather trips (node -> wreck -> deposit): data for the day-length decision in Stage 2. */
    var tripCount = 0; internal set
    var tripSeconds = 0f; internal set
    fun averageTripSeconds(): Float = if (tripCount == 0) 0f else tripSeconds / tripCount

    /** Survivors (stress walkers are appended after them). */
    var realCount = 0; internal set
    private val orderWoodFirst = intArrayOf(KIND_WOOD, KIND_STONE)
    private val orderStoneFirst = intArrayOf(KIND_STONE, KIND_WOOD)

    val wreckIdx get() = buildings.find(0)

    companion object {
        const val EV_CAMPFIRE_LIT = 1
        const val EV_HUT_READY = 2
        const val EV_STAGE_DONE = 3
        // events with a person: kind in the low byte, person index above it
        const val EV_HUNGRY = 4        // the bar fell and the stock is empty
        const val EV_STARVING = 5      // zero food: work slows down
        const val EV_DIED = 6
        const val EV_GAME_OVER = 7
        const val EV_GOAL_SURVIVED = 8
        const val EV_BORN = 9          // a child was born: the baby's index above the kind
        const val EV_HOUSE_READY = 10  // one more hut stands (not the first)
        const val EV_SHED_READY = 11   // a storage shed stands
        const val REGROW_CAP = 4096
    }

    /** Place the wreck with its top-left tile at (tx, ty) and spawn the two survivors below it. */
    fun crashAt(tx: Int, ty: Int) {
        addBuilding(0, tx, ty, B_DONE)
        stock[KIND_FOOD] = pcfg.needs.startRations
        spawnPerson(0, tx + 0.5f, ty + 2.5f)
        spawnPerson(1, tx + 2.5f, ty + 2.5f)
    }

    fun addBuilding(typeIdx: Int, tx: Int, ty: Int, state: Int): Int {
        val d = bcfg.types[typeIdx]
        val b = buildings.count++
        buildings.alive[b] = true; buildings.type[b] = typeIdx
        buildings.tx[b] = tx; buildings.ty[b] = ty; buildings.w[b] = d.w; buildings.h[b] = d.h
        buildings.state[b] = state.toByte(); buildings.progress[b] = 0f; buildings.work[b] = d.work.toFloat()
        buildings.builder[b] = -1
        for (y in ty until ty + d.h) for (x in tx until tx + d.w) {
            val i = map.idx(x, y)
            map.bld[i] = (b + 1).toShort()
            map.recomputeNav(i)
        }
        map.navVersion++
        return b
    }

    fun spawnPerson(sex: Int, tx: Float, ty: Float): Int {
        val p = people.count++
        people.x[p] = tx * TILE; people.y[p] = ty * TILE
        people.prevX[p] = people.x[p]; people.prevY[p] = people.y[p]
        people.sex[p] = sex.toByte()
        people.skin[p] = rng.nextInt(4).toByte()
        people.hair[p] = rng.nextInt(4).toByte()
        val names = if (sex == 0) pcfg.maleNames else pcfg.femaleNames
        people.nameIdx[p] = rng.nextInt(names.size).toShort()
        people.state[p] = S_IDLE.toByte()
        people.timer[p] = 0.5f
        people.food[p] = 1f; people.tired[p] = 0.1f * p // the two survivors do not get tired in the same minute
        rollCharacter(p, false)
        setBirthFromAge(p)
        people.fatherId[p] = -1; people.motherId[p] = -1; people.deathDay[p] = 0
        people.dueAt[p] = 0.0; people.dueFather[p] = -1; people.lastBirthDay[p] = NEVER_DAY
        realCount = people.count
        return p
    }

    /** Founders and old saves: the birth day follows from the age in years (a child's days are compressed, see [FamilyConfig]). */
    internal fun setBirthFromAge(p: Int) {
        val f = fam
        val age = people.age[p].toInt()
        val daysLived = if (age >= f.adultAge) f.adultDays + (age - f.adultAge) * world.calendar.daysPerYear else f.adultDays * age / f.adultAge
        people.birthDay[p] = day - Math.round(daysLived).toInt()
    }

    /** Days lived by [p] on game day [d]. */
    fun daysLived(p: Int, d: Int = day): Int = d - people.birthDay[p]

    fun isChild(p: Int): Boolean = daysLived(p) < fam.adultDays

    /** Age in years on game day [d]: a child runs 0..adultAge in adultDays, then one year per calendar year. */
    fun ageYears(p: Int, d: Int = day): Int {
        val f = fam
        val lived = daysLived(p, d)
        return if (lived < f.adultDays) (lived / f.adultDays * f.adultAge).toInt().coerceAtLeast(0)
        else f.adultAge + ((lived - f.adultDays) / world.calendar.daysPerYear).toInt()
    }

    fun isAlive(p: Int) = people.state[p].toInt() != S_DEAD

    /** Basic character: adult age, two different traits, small starting skill levels (1-4). Traits do not change work yet (Stage 12); levels change work speed a little (see [workFactor]). */
    private fun rollCharacter(p: Int, baby: Boolean) {
        val pp = people
        pp.age[p] = if (baby) 0 else (18 + charRng.nextInt(18)).toByte()
        val a = charRng.nextInt(TRAIT_COUNT)
        var b = charRng.nextInt(TRAIT_COUNT - 1)
        if (b >= a) b++
        pp.traits[p] = (1 shl a) or (1 shl b)
        for (k in 0 until pcfg.skills.list.size) {
            val level = if (baby) 1 else 1 + charRng.nextInt(7) / 2
            pp.skills[p * SKILL_CAP + k] = level.toShort()
            pp.skillXp[p * SKILL_CAP + k] = curve.at(level)
        }
    }

    // ======================= skills =======================

    /** Work speed of [p] in skill [k]: 1 at level 1, plus `speedPerLevel` for each level above it. A soft bonus on purpose. */
    fun workFactor(p: Int, k: Int): Float = 1f + (people.skills[p * SKILL_CAP + k] - 1) * pcfg.skills.speedPerLevel.toFloat()

    /** Give [amount] xp to skill [k] of person [p]. Levels follow the curve; the top level stops growing. A level-up goes to [levelUps]. */
    fun addXp(p: Int, k: Int, amount: Int) {
        if (amount <= 0) return
        val pp = people
        val i = p * SKILL_CAP + k
        val old = pp.skills[i].toInt()
        if (old >= curve.maxLevel) return
        val xp = minOf(pp.skillXp[i].toLong() + amount, curve.total.toLong()).toInt()
        pp.skillXp[i] = xp
        val level = curve.levelOf(xp)
        if (level > old) { pp.skills[i] = level.toShort(); levelUps.add((p shl 16) or (k shl 8) or level) }
    }

    private fun skillOfKind(kind: Int): Int = when (kind) { KIND_WOOD -> SK_WOOD; KIND_STONE -> SK_STONE; else -> -1 }

    fun nameOf(p: Int): String =
        (if (people.sex[p].toInt() == 0) pcfg.maleNames else pcfg.femaleNames)[people.nameIdx[p].toInt() % (if (people.sex[p].toInt() == 0) pcfg.maleNames.size else pcfg.femaleNames.size)]

    // ======================= step =======================

    fun step(dt: Float) {
        if (gameOver) return
        time += dt
        worldSeconds += dt
        val pp = people
        if (needsOn) {
            val h = calendar.hour(worldSeconds)
            val n = pcfg.needs
            night = if (n.nightStart > n.nightEnd) h >= n.nightStart || h < n.nightEnd else h >= n.nightStart && h < n.nightEnd
        }
        for (p in 0 until pp.count) { pp.prevX[p] = pp.x[p]; pp.prevY[p] = pp.y[p] }
        for (p in 0 until pp.count) if (!pp.dummy[p]) updatePerson(p, dt) else stepDummy(p, dt)
        if (needsOn) updateNeeds(dt)
        if (familyOn && !gameOver) familyDaily()
        if (regrowCount > 0) regrow()
        plannerAcc += dt
        if (plannerAcc >= pcfg.plannerInterval) { plannerAcc -= pcfg.plannerInterval.toFloat(); plan() }
    }

    private fun updatePerson(p: Int, dt: Float) {
        val pp = people
        when (pp.state[p].toInt()) {
            S_IDLE -> if (pp.timer[p] > 0f) pp.timer[p] -= dt
            S_WANDER -> if (follow(p, dt)) toIdle(p, rng.range(pcfg.wanderPauseMin.toFloat(), pcfg.wanderPauseMax.toFloat()))
            S_WALK_TO_NODE -> {
                if (!nodeAlive(p)) { abortJob(p); return }
                if (time - pp.reservedSince[p] > pcfg.reservationTimeout) { abortJob(p); return }
                if (follow(p, dt)) {
                    if (pp.state[p].toInt() != S_WALK_TO_NODE) return // path failed inside follow
                    pp.state[p] = S_WORK_NODE.toByte(); pp.timer[p] = 0f
                    pp.activity[p] = when (nodeKind(pp.jobTile[p])) { KIND_WOOD -> A_CHOP; KIND_FOOD -> A_PICK; else -> A_BREAK }.toByte()
                }
            }
            S_DEAD -> {}
            S_WALK_TO_EAT -> if (follow(p, dt)) {
                if (pp.state[p].toInt() == S_WALK_TO_EAT) { pp.state[p] = S_EAT.toByte(); pp.activity[p] = A_EAT.toByte(); pp.timer[p] = pcfg.needs.eatSeconds.toFloat() }
            }
            S_EAT -> { pp.timer[p] -= dt; if (pp.timer[p] <= 0f) eat(p) }
            S_WALK_TO_BED -> {
                val arrived = follow(p, dt)
                val st = pp.state[p].toInt()
                if (st == S_WALK_TO_BED && arrived) startSleep(p)
                else if (st == S_IDLE) startSleep(p) // no way to the bed: sleep where standing
            }
            S_SLEEP -> {
                val n = pcfg.needs
                val hungry = pp.food[p] <= 0f && stock[KIND_FOOD] > 0
                if ((!night && pp.tired[p] <= n.wakeBelow) || hungry) toIdle(p, 0.3f)
            }
            S_WORK_NODE -> work(p, dt)
            S_WALK_TO_STOCK -> if (follow(p, dt) && pp.state[p].toInt() == S_WALK_TO_STOCK) {
                pp.state[p] = S_DEPOSIT.toByte(); pp.timer[p] = 0.3f
            }
            S_DEPOSIT -> { pp.timer[p] -= dt; if (pp.timer[p] <= 0f) deposit(p) }
            S_WALK_TO_SITE -> {
                val b = pp.siteJob[p]
                if (!siteAlive(b, p)) { dropSite(p); return }
                if (follow(p, dt) && pp.state[p].toInt() == S_WALK_TO_SITE) {
                    pp.state[p] = S_BUILD.toByte(); pp.activity[p] = A_BUILD.toByte()
                }
            }
            S_BUILD -> {
                val b = pp.siteJob[p]
                if (!siteAlive(b, p)) { dropSite(p); return }
                // a higher building level works a little faster; every full second of work gives xp
                val sec = buildings.progress[b].toInt()
                buildings.progress[b] += dt * workFactor(p, SK_BUILD) * speedFactor(p)
                addXp(p, SK_BUILD, (buildings.progress[b].toInt() - sec) * pcfg.skills.list[SK_BUILD].xp)
                if (buildings.progress[b] >= buildings.work[b]) completeBuilding(b, p)
            }
        }
    }

    // ======================= needs =======================

    /** Work and walking slow down when the person has no food at all. */
    private fun speedFactor(p: Int): Float {
        var f = if (needsOn && people.food[p] <= 0f) pcfg.needs.weakSpeed.toFloat() else 1f
        if (people.age[p] >= fam.oldAge) f *= fam.oldWork.toFloat()
        return f
    }

    private fun toNodeActivity(kind: Int): Byte = when (kind) { KIND_WOOD -> A_TO_TREE; KIND_FOOD -> A_TO_BUSH; else -> A_TO_BOULDER }.toByte()

    private fun foodUrgent() = stock[KIND_FOOD] < pcfg.needs.foodUrgent

    private fun hungry(p: Int) = people.food[p] <= pcfg.needs.eatBelow

    /** Night, or too tired to go on. A hungry person with nothing to eat looks for berries instead of sleeping, until exhausted. */
    private fun sleepy(p: Int): Boolean {
        val n = pcfg.needs
        val t = people.tired[p]
        if (t >= n.exhausted) return true
        return night && t >= n.sleepAbove && !(hungry(p) && stock[KIND_FOOD] <= 0)
    }

    private fun needsAttention(p: Int): Boolean = (hungry(p) && stock[KIND_FOOD] > 0) || sleepy(p)

    /** An idle person eats when hungry and food is in stock, sleeps when tired; true if they set off. */
    private fun attendNeeds(p: Int): Boolean {
        val pp = people
        if (hungry(p) && stock[KIND_FOOD] > 0) {
            val w = wreckIdx
            if (w >= 0 && startPath(p, buildings.tx[w], buildings.ty[w], buildings.w[w], buildings.h[w], true)) {
                pp.state[p] = S_WALK_TO_EAT.toByte(); pp.activity[p] = A_TO_EAT.toByte()
                return true
            }
        }
        if (sleepy(p)) {
            val b = bedSpot()
            if (b >= 0 && startPath(p, buildings.tx[b], buildings.ty[b], buildings.w[b], buildings.h[b], true)) {
                pp.state[p] = S_WALK_TO_BED.toByte(); pp.activity[p] = A_TO_BED.toByte()
            } else startSleep(p) // no bed or no way there: sleep where standing
            return true
        }
        return false
    }

    /** The hut if it stands, else the campfire, else the wreck. */
    private fun bedSpot(): Int {
        var b = buildings.find(bcfg.index("hut"), true)
        if (b < 0) b = buildings.find(bcfg.index("campfire"), true)
        return if (b >= 0) b else wreckIdx
    }

    private fun startSleep(p: Int) {
        val pp = people
        pp.state[p] = S_SLEEP.toByte(); pp.activity[p] = A_SLEEP.toByte(); pp.pathLen[p] = 0; pp.pathPos[p] = 0
    }

    private fun eat(p: Int) {
        val pp = people
        if (stock[KIND_FOOD] > 0) {
            stock[KIND_FOOD]--; eaten++
            pp.food[p] = minOf(pcfg.needs.foodMax.toFloat(), pp.food[p] + pcfg.needs.ration.toFloat())
            pp.starving[p] = 0f
            if (stock[KIND_FOOD] == 0) events.add(EV_HUNGRY)
        }
        toIdle(p, pcfg.pause.toFloat())
    }

    private fun updateNeeds(dt: Float) {
        val pp = people
        val n = pcfg.needs
        val dayLen = world.calendar.dayLength.toFloat()
        val drain = (n.foodPerDay * dt / dayLen).toFloat()
        val tire = (n.tirePerDay * dt / dayLen).toFloat()
        val rest = (n.restPerDay * dt / dayLen).toFloat()
        val limit = (n.starveDays * dayLen).toFloat()
        var alive = 0
        for (p in 0 until realCount) {
            if (pp.state[p].toInt() == S_DEAD) continue
            alive++
            pp.food[p] = maxOf(0f, pp.food[p] - if (pp.age[p] < fam.adultAge && isChild(p)) drain * fam.childFood.toFloat() else drain)
            pp.tired[p] = if (pp.state[p].toInt() == S_SLEEP) maxOf(0f, pp.tired[p] - rest) else minOf(1f, pp.tired[p] + tire)
            if (pp.food[p] <= 0f) {
                if (pp.starving[p] == 0f && stock[KIND_FOOD] <= 0) events.add(EV_STARVING or (p shl 8))
                pp.starving[p] += dt
                if (pp.starving[p] >= limit) { die(p); alive-- }
            } else pp.starving[p] = 0f
        }
        if (realCount > 0 && alive == 0 && !gameOver) { gameOver = true; overDay = day; events.add(EV_GAME_OVER); return }
        if (!survivedGoal && alive > 0 && day > n.goalDays) { survivedGoal = true; events.add(EV_GOAL_SURVIVED) }
    }

    /** Death: the person stays where they fell. Goods in hand go to the stock, a reserved node and a build site are freed. */
    private fun die(p: Int) {
        val pp = people
        if (pp.carryAmt[p] > 0) { stock[pp.carryKind[p].toInt()] += pp.carryAmt[p].toInt(); pp.carryAmt[p] = 0; pp.carryKind[p] = 0 }
        release(p)
        val b = pp.siteJob[p]
        if (b >= 0 && buildings.alive[b] && buildings.builder[b] == p) buildings.builder[b] = -1
        pp.siteJob[p] = -1
        pp.state[p] = S_DEAD.toByte(); pp.activity[p] = A_DEAD.toByte()
        pp.deathDay[p] = day; pp.dueAt[p] = 0.0; pp.dueFather[p] = -1
        pp.pathLen[p] = 0; pp.pathPos[p] = 0; pp.timer[p] = 0f
        events.add(EV_DIED or (p shl 8))
    }

    /** People still alive among the survivors. */
    fun aliveCount(): Int { var n = 0; for (p in 0 until realCount) if (people.state[p].toInt() != S_DEAD) n++; return n }

    /** Finished buildings and huts other than the wreck, for the end summary. */
    fun builtCount(): Int { var n = 0; for (b in 1 until buildings.count) if (buildings.alive[b] && buildings.state[b].toInt() == B_DONE) n++; return n }

    // ======================= family (Stage 4) =======================

    private fun hutsDone(): Int { var n = 0; val t = bcfg.index("hut"); for (b in 0 until buildings.count) if (buildings.alive[b] && buildings.type[b] == t && buildings.state[b].toInt() == B_DONE) n++; return n }

    /** Bed places in finished buildings. */
    fun housingCapacity(): Int {
        var n = 0
        for (b in 0 until buildings.count) if (buildings.alive[b] && buildings.state[b].toInt() == B_DONE) n += bcfg.types[buildings.type[b]].housingSlots
        return n
    }

    fun pregnantCount(): Int { var n = 0; for (p in 0 until realCount) if (people.dueAt[p] > 0.0 && isAlive(p)) n++; return n }
    fun childCount(): Int { var n = 0; for (p in 0 until realCount) if (isAlive(p) && isChild(p)) n++; return n }

    /** Beds in use: living people plus places reserved for unborn children. */
    fun housingUsed(): Int = aliveCount() + pregnantCount()

    /** Once per game day: ageing, death of old age, new pregnancies. */
    private fun familyDaily() {
        val d = day
        if (d == lastFamilyDay) return
        lastFamilyDay = d
        val pp = people
        for (p in 0 until realCount) if (isAlive(p)) pp.age[p] = ageYears(p, d).coerceAtMost(127).toByte()
        for (p in 0 until realCount) {
            if (!isAlive(p) || pp.age[p] < fam.oldAge) continue
            if (famRng.nextFloat() < fam.oldDeathPerDay) die(p)
        }
        if (gameOver || dummyCount > 0) return
        var used = housingUsed()
        val cap = housingCapacity()
        for (p in 0 until realCount) {
            if (!isAlive(p) || pp.sex[p].toInt() != 1 || pp.dueAt[p] > 0.0) continue
            if (isChild(p) || pp.age[p] > fam.fertileMaxAge || d - pp.lastBirthDay[p] < fam.birthIntervalDays) continue
            if (used + 1 > cap || used + 1 > fam.maxPeople) break
            val need = (used + 1) * fam.foodReserveDays * pcfg.needs.foodPerDay / pcfg.needs.ration
            if (needsOn && stock[KIND_FOOD] < need) break
            val man = partnerOf(p)
            if (man < 0) continue
            pp.dueAt[p] = worldSeconds + fam.pregnancyDays * world.calendar.dayLength
            pp.dueFather[p] = man
            used++
        }
    }

    private fun related(a: Int, b: Int): Boolean {
        if (fam.allowFamilyPairs) return false // the author's decision: any man and woman may have a child
        val pp = people
        if (pp.fatherId[a] == b || pp.motherId[a] == b || pp.fatherId[b] == a || pp.motherId[b] == a) return true // parent and child
        val f = pp.fatherId[a]; val m = pp.motherId[a]
        return (f >= 0 && f == pp.fatherId[b]) || (m >= 0 && m == pp.motherId[b])
    }

    /** First living adult man the woman may have a child with, or -1. Pair formation proper comes with Stage 12. */
    private fun partnerOf(w: Int): Int {
        for (m in 0 until realCount) {
            if (!isAlive(m) || people.sex[m].toInt() != 0 || isChild(m) || related(w, m)) continue
            return m
        }
        return -1
    }

    private fun births() {
        if (dummyCount > 0) return
        val pp = people
        for (m in 0 until realCount) {
            if (pp.dueAt[m] <= 0.0 || worldSeconds < pp.dueAt[m]) continue
            if (!isAlive(m)) { pp.dueAt[m] = 0.0; continue }
            giveBirth(m)
        }
    }

    private fun giveBirth(m: Int) {
        val pp = people
        val f = pp.dueFather[m]
        pp.dueAt[m] = 0.0; pp.dueFather[m] = -1
        pp.lastBirthDay[m] = day
        val b = spawnPerson(famRng.nextInt(2), pp.x[m] / TILE, pp.y[m] / TILE)
        pp.fatherId[b] = f; pp.motherId[b] = m
        // looks come from a parent, with a small chance of change
        val from = if (f >= 0 && famRng.nextInt(2) == 0) f else m
        pp.skin[b] = if (famRng.nextInt(10) == 0) famRng.nextInt(4).toByte() else pp.skin[from]
        pp.hair[b] = if (famRng.nextInt(10) == 0) famRng.nextInt(4).toByte() else pp.hair[from]
        val names = if (pp.sex[b].toInt() == 0) pcfg.maleNames else pcfg.femaleNames
        pp.nameIdx[b] = famRng.nextInt(names.size).toShort()
        rollCharacter(b, true)
        pp.birthDay[b] = day
        pp.food[b] = 1f; pp.tired[b] = 0f
        events.add(EV_BORN or (b shl 8))
    }

    /** Kin of [p] for the person card: "Мати: Оксана", "Брат: Тарас, Данило" ... */
    fun kinLines(p: Int): List<String> = Kinship.lines(people, realCount, p) { nameOf(it) }

    /** One line of the Book of births (for the UI and tests). */
    fun bookLine(p: Int): String {
        val pp = people
        val parents = if (pp.motherId[p] < 0) "батьки невідомі" else "батьки: ${nameOf(pp.motherId[p])} і ${if (pp.fatherId[p] >= 0) nameOf(pp.fatherId[p]) else "?"}"
        return "${nameOf(p)}, день народження ${pp.birthDay[p]}, $parents" + if (pp.deathDay[p] > 0) ", помер(ла) у день ${pp.deathDay[p]}" else ""
    }

    // ======================= meteor and stress =======================

    /** Meteor: destroys trees, boulders, campfire and hut (and sites) within [r] tiles. The wreck and people survive. */
    fun destroyArea(cx: Int, cy: Int, r: Int) {
        for (ty in cy - r..cy + r) for (tx in cx - r..cx + r) {
            if (!map.inside(tx, ty)) continue
            val dx = tx - cx; val dy = ty - cy
            if (dx * dx + dy * dy > r * r) continue
            val i = map.idx(tx, ty)
            if (map.obj[i].toInt() != 0) { map.setObject(tx, ty, 0, 0); map.reservedBy[i] = 0 }
            val b = map.bld[i].toInt() - 1
            if (b >= 0) removeBuilding(b)
        }
    }

    /** Debug: add [n] dummy walkers around a tile. They steer locally and never use pathfinding. */
    fun spawnDummies(n: Int, tx: Int, ty: Int) {
        var added = 0
        var tries = 0
        while (added < n && people.count < PERSON_CAP && tries < n * 20) {
            tries++
            val x = tx + rng.nextInt(61) - 30; val y = ty + rng.nextInt(61) - 30
            if (!map.isWalkable(x, y)) continue
            val p = people.count++
            people.dummy[p] = true
            people.x[p] = (x + rng.nextFloat()) * TILE; people.y[p] = (y + rng.nextFloat()) * TILE
            people.prevX[p] = people.x[p]; people.prevY[p] = people.y[p]
            people.sex[p] = rng.nextInt(2).toByte(); people.skin[p] = rng.nextInt(4).toByte(); people.hair[p] = rng.nextInt(4).toByte()
            people.state[p] = S_WANDER.toByte()
            val a = rng.nextFloat() * 6.2831855f
            people.vx[p] = Math.cos(a.toDouble()).toFloat() * pcfg.speedTiles.toFloat() * TILE
            people.vy[p] = Math.sin(a.toDouble()).toFloat() * pcfg.speedTiles.toFloat() * TILE
            added++
        }
    }

    fun clearDummies() { people.count = realCount }
    val dummyCount get() = people.count - realCount

    private fun stepDummy(p: Int, dt: Float) {
        val pp = people
        val nx = pp.x[p] + pp.vx[p] * dt
        val ny = pp.y[p] + pp.vy[p] * dt
        if (map.isWalkable((nx / TILE).toInt(), (ny / TILE).toInt()) && rng.nextInt(200) != 0) {
            pp.x[p] = nx; pp.y[p] = ny
            if (pp.vx[p] > 0f) pp.facing[p] = 0 else pp.facing[p] = 1
        } else {
            val a = rng.nextFloat() * 6.2831855f
            val sp = pcfg.speedTiles.toFloat() * TILE
            pp.vx[p] = Math.cos(a.toDouble()).toFloat() * sp; pp.vy[p] = Math.sin(a.toDouble()).toFloat() * sp
        }
    }

    // ======================= construction =======================

    private fun siteAlive(b: Int, p: Int) = b >= 0 && buildings.alive[b] && buildings.state[b].toInt() == B_SITE && buildings.builder[b] == p

    private fun dropSite(p: Int) {
        val b = people.siteJob[p]
        if (b >= 0 && buildings.alive[b] && buildings.builder[b] == p) buildings.builder[b] = -1
        people.siteJob[p] = -1
        toIdle(p, 0f)
    }

    private fun completeBuilding(b: Int, p: Int) {
        buildings.state[b] = B_DONE.toByte()
        buildings.builder[b] = -1
        people.siteJob[p] = -1
        toIdle(p, pcfg.pause.toFloat())
        when (bcfg.types[buildings.type[b]].id) {
            "campfire" -> events.add(EV_CAMPFIRE_LIT)
            "hut" -> events.add(if (buildings.count > 0 && hutsDone() <= 1) EV_HUT_READY else EV_HOUSE_READY)
            "shed" -> events.add(EV_SHED_READY)
        }
        if (!stage1Done && starterDone()) { stage1Done = true; events.add(EV_STAGE_DONE) }
    }

    /** Remove a building or site (meteor). The wreck is indestructible. */
    fun removeBuilding(b: Int) {
        if (!buildings.alive[b] || buildings.type[b] == 0) return
        for (y in buildings.ty[b] until buildings.ty[b] + buildings.h[b]) for (x in buildings.tx[b] until buildings.tx[b] + buildings.w[b]) {
            val i = map.idx(x, y); map.bld[i] = 0; map.recomputeNav(i)
        }
        map.navVersion++
        buildings.alive[b] = false
        val bd = buildings.builder[b]
        if (bd >= 0 && people.siteJob[bd] == b) dropSite(bd)
    }

    // ======================= planner (Stage 5) =======================

    /** One line of the planner panel: a rule whose conditions hold, what it builds and where it stands. */
    class PlanLine(val rule: PlannerRule, val status: String)
    /** What the planner sees now, best first (for the panel "why is nothing being built"). Rebuilt every planner tick. */
    var planLines: List<PlanLine> = emptyList(); private set
    /** Building type the head rule wants right now, or -1: gatherers collect its cost first. */
    private var wantIdx = -1

    /** Storage per resource: the wreck's cap plus every finished shed. */
    fun stockCap(): Int {
        var n = pcfg.wreckCap
        for (b in 0 until buildings.count) if (buildings.alive[b] && buildings.state[b].toInt() == B_DONE) n += bcfg.types[buildings.type[b]].storage
        return n
    }

    private fun starterDone(): Boolean = buildings.find(bcfg.index("campfire"), true) >= 0 && buildings.find(bcfg.index("hut"), true) >= 0

    private fun countOf(typeIdx: Int, doneOnly: Boolean = false): Int {
        var n = 0
        for (b in 0 until buildings.count) if (buildings.alive[b] && buildings.type[b] == typeIdx && (!doneOnly || buildings.state[b].toInt() == B_DONE)) n++
        return n
    }

    private fun holds(c: Condition): Boolean = when (c.type) {
        "none" -> countOf(bcfg.index(c.building)) == 0
        "done" -> countOf(bcfg.index(c.building), true) > 0
        "housing_short" -> housingShort()
        "population_at_least" -> aliveCount() >= c.count
        "stock_full" -> { val cap = stockCap(); stock[KIND_WOOD] * 100 >= c.percent * cap || stock[KIND_STONE] * 100 >= c.percent * cap }
        else -> false
    }

    /** The next child would not fit, somebody could still have one. */
    private fun housingShort(): Boolean {
        if (!familyOn || housingUsed() + 1 <= housingCapacity() || aliveCount() >= fam.maxPeople) return false
        for (p in 0 until realCount) if (isAlive(p) && people.sex[p].toInt() == 1 && people.age[p] <= fam.fertileMaxAge) return true
        return false
    }

    private fun anySite(): Boolean {
        for (b in 0 until buildings.count) if (buildings.alive[b] && buildings.state[b].toInt() == B_SITE) return true
        return false
    }

    private fun noNodes(kind: Int): Boolean {
        val type = world.objectIndex(if (kind == KIND_WOOD) "tree" else "boulder")
        var n = 0
        for (c in map.chunkNodes[type]) n += c
        return n == 0
    }

    /**
     * Runs the rules (priority order). Every rule whose conditions hold gets a status; the first one with no site yet is the head:
     * it is paid for and started when the stock allows and a place exists. One site at a time. Cost depends on the number of rules, not people.
     */
    private fun plannerTick() {
        if (buildings.count == 0 || buildings.count >= BUILDING_CAP - 2) return
        val lines = ArrayList<PlanLine>()
        var head = true
        wantIdx = -1
        for (r in bcfg.planner) {
            if (!r.when_.all { holds(it) }) continue
            val idx = bcfg.index(r.build)
            if (countOf(idx) >= r.limit) continue
            val site = buildings.find(idx).let { if (it >= 0 && buildings.state[it].toInt() == B_SITE) it else -1 }
            if (site >= 0) { lines.add(PlanLine(r, "будується ${(buildings.progress[site] / buildings.work[site].coerceAtLeast(0.01f) * 100f).toInt().coerceIn(0, 100)}%")); continue }
            if (!head) { lines.add(PlanLine(r, "у черзі")); continue }
            head = false
            val d = bcfg.types[idx]
            wantIdx = idx
            if (anySite()) { lines.add(PlanLine(r, "чекає: будується інша будівля")); continue }
            if (stock[KIND_WOOD] < d.wood || stock[KIND_STONE] < d.stone) {
                val why = StringBuilder("бракує:")
                if (stock[KIND_WOOD] < d.wood) why.append(" дерево ${stock[KIND_WOOD]}/${d.wood}").append(if (noNodes(KIND_WOOD)) " (дерев на карті немає)" else "")
                if (stock[KIND_STONE] < d.stone) why.append(" камінь ${stock[KIND_STONE]}/${d.stone}").append(if (noNodes(KIND_STONE)) " (каменю на карті немає)" else "")
                lines.add(PlanLine(r, why.toString())); continue
            }
            val place = findSite(d.w, d.h, idx)
            if (place == null) { lines.add(PlanLine(r, "немає вільного місця")); continue }
            stock[KIND_WOOD] -= d.wood; stock[KIND_STONE] -= d.stone
            spent[KIND_WOOD] += d.wood; spent[KIND_STONE] += d.stone
            addBuilding(idx, place % map.width, place / map.width, B_SITE)
            lines.add(PlanLine(r, "починається"))
        }
        planLines = lines
    }

    /** Top-left tile of a free spot: campfire 2-5 tiles from the wreck, others 3-7 tiles from the campfire. */
    private fun findSite(w: Int, h: Int, typeIdx: Int): Int? {
        val isCampfire = bcfg.types[typeIdx].id == "campfire"
        val ref = if (isCampfire) wreckIdx else buildings.find(bcfg.index("campfire"), true).let { if (it >= 0) it else wreckIdx }
        if (ref < 0) return null
        val cx = buildings.tx[ref] + buildings.w[ref] / 2
        val cy = buildings.ty[ref] + buildings.h[ref] / 2
        val minD = if (isCampfire) 3 else 3
        val boost = bcfg.types[typeIdx].boostResource
        val maxD = if (isCampfire) 5 else if (boost != "") 12 else 7
        val wr = wreckIdx
        val sx = buildings.tx[wr] + buildings.w[wr] / 2
        val sy = buildings.ty[wr] + buildings.h[wr] // first tile below the wreck
        for (widen in 0..4) {
            val cands = ArrayList<Int>()
            val hi = maxD + widen * 3
            for (dy in -hi..hi) for (dx in -hi..hi) {
                val d = maxOf(Math.abs(dx), Math.abs(dy))
                if (d < minD || d > hi) continue
                val tx = cx + dx - w / 2; val ty = cy + dy - h / 2
                if (siteFree(tx, ty, w, h)) cands.add(ty * map.width + tx)
            }
            if (boost != "" && cands.isNotEmpty()) { // a post goes where the resource is thickest
                val type = world.objectIndex(if (boost == "wood") "tree" else "boulder")
                val sample = ArrayList<Int>()
                for (k in 0 until minOf(40, cands.size)) sample.add(cands.removeAt(rng.nextInt(cands.size)))
                fun score(c: Int): Int {
                    var n = 0
                    val cx2 = c % map.width; val cy2 = c / map.width
                    for (y in cy2 - 8..cy2 + 8) for (x in cx2 - 8..cx2 + 8) if (map.inside(x, y) && map.obj[map.idx(x, y)].toInt() == type) n++
                    return n
                }
                sample.sortByDescending { score(it) }
                cands.clear(); cands.addAll(0, sample.reversed()) // popped from the end: best first
            }
            var tries = 0
            while (cands.isNotEmpty() && tries < 20) {
                val k = if (boost != "") cands.size - 1 else rng.nextInt(cands.size)
                val c = cands.removeAt(k); tries++
                // the wreck must stay connected to the site
                val n = path.find(sx, sy, c % map.width, c / map.width, w, h, true, scratchPath, 0, PATH_CAP)
                if (n >= 0) return c
            }
        }
        return null
    }

    /** The rectangle and a one-tile margin must be dry, empty ground. */
    private fun siteFree(tx: Int, ty: Int, w: Int, h: Int): Boolean {
        for (y in ty - 1..ty + h) for (x in tx - 1..tx + w) {
            if (!map.inside(x, y)) return false
            if (map.nav[map.idx(x, y)].toInt() == 0) return false
        }
        return true
    }

    private fun assignBuild(p: Int): Boolean {
        val pp = people
        for (b in 0 until buildings.count) {
            if (!buildings.alive[b] || buildings.state[b].toInt() != B_SITE || buildings.builder[b] != -1) continue
            if (!startPath(p, buildings.tx[b], buildings.ty[b], buildings.w[b], buildings.h[b], true)) continue
            buildings.builder[b] = p; pp.siteJob[p] = b
            pp.state[p] = S_WALK_TO_SITE.toByte(); pp.activity[p] = A_TO_SITE.toByte()
            return true
        }
        return false
    }

    private fun toIdle(p: Int, pause: Float) {
        people.state[p] = S_IDLE.toByte(); people.timer[p] = pause; people.activity[p] = A_IDLE.toByte()
    }

    // ======================= gathering =======================

    private fun kindOfResource(res: String) = when (res) { "wood" -> KIND_WOOD; "stone" -> KIND_STONE; "food" -> KIND_FOOD; else -> KIND_NONE }
    /** A used-up node: trees and boulders vanish, a bush turns into a bare one and grows back later. */
    private fun emptyNode(t: Int) {
        val x = t % map.width; val y = t / map.width
        val o = map.obj[t].toInt()
        val def = world.objects[o - 1]
        val bare = if (def.depleted.isEmpty()) 0 else world.objectIndex(def.depleted)
        if (bare <= 0) { map.setObject(x, y, 0, 0); return }
        map.setObject(x, y, bare, world.objects[bare - 1].amount)
        if (regrowCount >= REGROW_CAP) return // far too many at once: this one stays bare
        val days = def.regrowMin + needRng.nextFloat() * (def.regrowMax - def.regrowMin)
        regrowTile[regrowCount] = t; regrowType[regrowCount] = o.toByte()
        regrowAt[regrowCount] = worldSeconds + days * world.calendar.dayLength
        regrowCount++
    }

    /** Bare bushes whose time has come bear berries again (a meteor or a building on the tile cancels it). */
    private fun regrow() {
        var k = 0
        while (k < regrowCount) {
            if (regrowAt[k] > worldSeconds) { k++; continue }
            val t = regrowTile[k]
            val o = regrowType[k].toInt()
            val bare = world.objectIndex(world.objects[o - 1].depleted)
            if (map.obj[t].toInt() == bare && map.reservedBy[t].toInt() == 0)
                map.setObject(t % map.width, t / map.width, o, world.objects[o - 1].amount)
            else if (map.obj[t].toInt() == bare) { k++; continue } // someone stands by it: try again later
            regrowCount--
            regrowTile[k] = regrowTile[regrowCount]; regrowType[k] = regrowType[regrowCount]; regrowAt[k] = regrowAt[regrowCount]
        }
    }

    private fun nodeKind(tile: Int): Int {
        val o = map.obj[tile].toInt()
        return if (o == 0) KIND_NONE else kindOfResource(world.objects[o - 1].resource)
    }

    private fun nodeAlive(p: Int): Boolean {
        val t = people.jobTile[p]
        return t >= 0 && map.obj[t].toInt() != 0 && map.reservedBy[t].toInt() == p + 1
    }

    private fun release(p: Int) {
        val t = people.jobTile[p]
        if (t >= 0 && map.reservedBy[t].toInt() == p + 1) map.reservedBy[t] = 0
        people.jobTile[p] = -1
        people.freeJob[p] = false
    }

    /** The node vanished, timed out or cannot be reached: drop the job and go back to the planner. */
    private fun abortJob(p: Int) {
        release(p)
        toIdle(p, 0f)
        if (people.carryAmt[p] > 0) sendToStock(p)
    }

    private fun work(p: Int, dt: Float) {
        val pp = people
        val t = pp.jobTile[p]
        if (!nodeAlive(p)) { abortJob(p); return }
        val def = world.objects[map.obj[t].toInt() - 1]
        val sk = skillOfKind(kindOfResource(def.resource))
        pp.timer[p] += (if (sk >= 0) dt * workFactor(p, sk) * postBoost(t, def.resource) else dt) * speedFactor(p)
        while (pp.timer[p] >= def.secondsPerUnit && map.objAmt[t] > 0 && pp.carryAmt[p] < pcfg.carry) {
            pp.timer[p] -= def.secondsPerUnit.toFloat()
            map.objAmt[t] = (map.objAmt[t] - 1).toByte()
            pp.carryKind[p] = kindOfResource(def.resource).toByte()
            pp.carryAmt[p] = (pp.carryAmt[p] + 1).toByte()
            gathered[pp.carryKind[p].toInt()]++
            if (sk >= 0) addXp(p, sk, pcfg.skills.list[sk].xp) // one gathered unit = one action
        }
        if (map.objAmt[t].toInt() <= 0) {
            emptyNode(t)
            release(p)
            sendToStock(p)
        } else if (pp.carryAmt[p] >= pcfg.carry) {
            sendToStock(p) // the node stays reserved: this person comes back for the rest
        }
    }

    /** The finished drop-off (wreck, shed, post) nearest to person [p], or the wreck. */
    private fun nearestDropOff(p: Int): Int {
        val tx = people.tileX(p); val ty = people.tileY(p)
        var best = wreckIdx
        var bestD = Int.MAX_VALUE
        for (b in 0 until buildings.count) {
            if (!buildings.alive[b] || buildings.state[b].toInt() != B_DONE) continue
            val d = bcfg.types[buildings.type[b]]
            if (b != 0 && !d.dropOff && d.storage == 0) continue
            val dx = maxOf(buildings.tx[b] - tx, tx - (buildings.tx[b] + buildings.w[b] - 1), 0)
            val dy = maxOf(buildings.ty[b] - ty, ty - (buildings.ty[b] + buildings.h[b] - 1), 0)
            val dist = dx * dx + dy * dy
            if (dist < bestD) { bestD = dist; best = b }
        }
        return best
    }

    /** Speed factor of gathering at node tile [t]: the best post of that resource within its radius, else 1. */
    private fun postBoost(t: Int, resource: String): Float {
        var best = 1.0
        val nx = t % map.width; val ny = t / map.width
        for (b in 0 until buildings.count) {
            if (!buildings.alive[b] || buildings.state[b].toInt() != B_DONE) continue
            val d = bcfg.types[buildings.type[b]]
            if (d.boostResource != resource || d.boostSpeed <= best) continue
            if (maxOf(Math.abs(buildings.tx[b] - nx), Math.abs(buildings.ty[b] - ny)) <= d.boostRadius) best = d.boostSpeed
        }
        return best.toFloat()
    }

    private fun sendToStock(p: Int) {
        val pp = people
        val w = nearestDropOff(p)
        pp.activity[p] = A_CARRY.toByte()
        if (w >= 0 && startPath(p, buildings.tx[w], buildings.ty[w], buildings.w[w], buildings.h[w], true)) {
            pp.state[p] = S_WALK_TO_STOCK.toByte()
        } else {
            release(p)
            pp.state[p] = S_IDLE.toByte(); pp.timer[p] = 1f; pp.activity[p] = A_NO_PATH.toByte()
        }
    }

    private fun deposit(p: Int) {
        val pp = people
        stock[pp.carryKind[p].toInt()] += pp.carryAmt[p].toInt()
        tripCount++; tripSeconds += time - pp.tripStart[p]
        val kind = pp.carryKind[p].toInt()
        pp.carryAmt[p] = 0; pp.carryKind[p] = 0
        // a hungry or sleepy person stops here: the planner sends them to eat or to bed first
        if (needsOn && needsAttention(p)) { release(p); toIdle(p, 0f); return }
        // keep working the same node if it still exists and the stock is still short (a task),
        // or, for free gathering, while no task is waiting and the stock is below the cap
        val task = nodeAlive(p) && deficit(kind) > 0
        val free = !task && nodeAlive(p) && pp.freeJob[p] && stock[kind] < stockCap() && !taskWaiting()
        if (task || free) {
            if (task) pp.freeJob[p] = false
            val t = pp.jobTile[p]
            if (startPath(p, t % map.width, t / map.width, 1, 1, true)) {
                pp.tripStart[p] = time
                pp.state[p] = S_WALK_TO_NODE.toByte()
                pp.activity[p] = toNodeActivity(kind)
                return
            }
        }
        release(p)
        toIdle(p, pcfg.pause.toFloat())
    }

    /** What the settlement still wants, per kind: the cost of the building the planner wants now, else the stock targets. */
    fun needed(kind: Int): Int {
        if (kind == KIND_FOOD) {
            if (!needsOn) return 0
            // with a family the stock must also cover the reserve for one more mouth (see FamilyConfig.foodReserveDays)
            val reserve = if (familyOn) Math.ceil((aliveCount() + pregnantCount() + 1) * fam.foodReserveDays * pcfg.needs.foodPerDay / pcfg.needs.ration).toInt() else 0
            return maxOf(pcfg.needs.foodTarget, reserve)
        }
        if (wantIdx >= 0) { val d = bcfg.types[wantIdx]; return if (kind == KIND_WOOD) d.wood else if (kind == KIND_STONE) d.stone else 0 }
        return if (kind == KIND_WOOD) pcfg.stockWood else if (kind == KIND_STONE) pcfg.stockStone else 0
    }

    /** Wanted - in stock - already on the way (carried, or about to be taken from a reserved node). */
    fun deficit(kind: Int): Int {
        var inflight = 0
        val pp = people
        for (p in 0 until pp.count) {
            if (pp.dummy[p]) continue
            if (pp.freeJob[p]) continue // free gathering never counts as covering a task
            when (pp.state[p].toInt()) {
                S_WALK_TO_NODE, S_WORK_NODE -> {
                    val t = pp.jobTile[p]
                    if (t >= 0 && nodeKind(t) == kind) inflight += minOf(pcfg.carry, pp.carryAmt[p] + map.objAmt[t])
                }
                S_WALK_TO_STOCK, S_DEPOSIT -> if (pp.carryKind[p].toInt() == kind) inflight += pp.carryAmt[p]
            }
        }
        return needed(kind) - stock[kind] - inflight
    }

    private fun blacklisted(p: Int, tile: Int): Boolean {
        val base = p * BLACK_SLOTS
        for (k in 0 until BLACK_SLOTS) if (people.blackTile[base + k] == tile && time < people.blackUntil[base + k]) return true
        return false
    }

    /** Remember an unreachable node for a while. Several are kept: a cluster of walled-in boulders must not stall the search. */
    private fun blacklist(p: Int, tile: Int) {
        val pp = people
        val k = p * BLACK_SLOTS + pp.blackHead[p]
        pp.blackTile[k] = tile; pp.blackUntil[k] = time + pcfg.blacklistSeconds.toFloat()
        pp.blackHead[p] = ((pp.blackHead[p] + 1) % BLACK_SLOTS).toByte()
    }

    /** Nearest free node of [objType] around the person, searching chunk rings outward. */
    fun findNode(p: Int, objType: Int): Int {
        val pp = people
        val px = pp.tileX(p); val py = pp.tileY(p)
        val r = pcfg.searchRadius
        val pcx = px / CHUNK; val pcy = py / CHUNK
        val maxRing = r / CHUNK + 1
        var best = -1; var bestD = Int.MAX_VALUE; var foundRing = -1
        val counts = map.chunkNodes[objType]
        for (ring in 0..maxRing) {
            if (foundRing >= 0 && ring > foundRing + 1) break
            for (cy in pcy - ring..pcy + ring) for (cx in pcx - ring..pcx + ring) {
                if (maxOf(Math.abs(cx - pcx), Math.abs(cy - pcy)) != ring) continue
                if (cx < 0 || cy < 0 || cx >= map.chunksX || cy >= map.chunksY) continue
                if (counts[cy * map.chunksX + cx].toInt() == 0) continue
                for (ty in cy * CHUNK until (cy + 1) * CHUNK) for (tx in cx * CHUNK until (cx + 1) * CHUNK) {
                    val i = ty * map.width + tx
                    if (map.obj[i].toInt() != objType || map.reservedBy[i].toInt() != 0 || blacklisted(p, i)) continue
                    val dx = tx - px; val dy = ty - py
                    if (maxOf(Math.abs(dx), Math.abs(dy)) > r) continue
                    val d = dx * dx + dy * dy
                    if (d < bestD) { bestD = d; best = i; if (foundRing < 0) foundRing = ring }
                }
            }
        }
        return best
    }

    /** Try to give [p] a gathering job for [kind]. Returns true if a job was started. */
    private fun assignGather(p: Int, kind: Int, free: Boolean = false): Boolean {
        val pp = people
        val objType = when (kind) { KIND_WOOD -> world.objectIndex("tree"); KIND_FOOD -> world.objectIndex("bush"); else -> world.objectIndex("boulder") }
        repeat(6) {
            val node = findNode(p, objType)
            if (node < 0) { pp.activity[p] = A_NO_NODES.toByte(); return false }
            pp.jobTile[p] = node
            map.reservedBy[node] = (p + 1).toShort()
            pp.reservedSince[p] = time
            if (startPath(p, node % map.width, node / map.width, 1, 1, true)) {
                pp.tripStart[p] = time
                pp.state[p] = S_WALK_TO_NODE.toByte()
                pp.activity[p] = toNodeActivity(kind)
                pp.freeJob[p] = free
                return true
            }
            release(p)
            blacklist(p, node)
            pp.activity[p] = A_NO_PATH.toByte()
        }
        return false
    }

    // ======================= movement =======================

    /** Start walking to a goal rectangle. Returns false if there is no path. */
    fun startPath(p: Int, gx: Int, gy: Int, gw: Int, gh: Int, adjacent: Boolean): Boolean {
        val pp = people
        pp.goalX[p] = gx; pp.goalY[p] = gy; pp.goalW[p] = gw; pp.goalH[p] = gh; pp.goalAdj[p] = adjacent
        val n = path.find(pp.tileX(p), pp.tileY(p), gx, gy, gw, gh, adjacent, pp.path, p * PATH_CAP, PATH_CAP)
        if (n < 0) return false
        pp.pathLen[p] = n.toShort(); pp.pathPos[p] = 0
        return true
    }

    /** Move along the path. Returns true when the end is reached. */
    private fun follow(p: Int, dt: Float): Boolean {
        val pp = people
        var budget = (pcfg.speedTiles * TILE * dt).toFloat() * speedFactor(p)
        while (budget > 0f) {
            if (pp.pathPos[p] >= pp.pathLen[p]) return true
            val node = pp.path[p * PATH_CAP + pp.pathPos[p]]
            if (map.nav[node].toInt() == 0) { // the next tile got blocked: replan to the same goal
                if (!startPath(p, pp.goalX[p], pp.goalY[p], pp.goalW[p], pp.goalH[p], pp.goalAdj[p])) {
                    pp.pathLen[p] = 0; pp.pathPos[p] = 0
                    onPathFailed(p)
                    return false
                }
                continue
            }
            val tx = (node % map.width + 0.5f) * TILE
            val ty = (node / map.width + 0.5f) * TILE
            val dx = tx - pp.x[p]; val dy = ty - pp.y[p]
            val d = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
            if (dx > 0.01f) pp.facing[p] = 0 else if (dx < -0.01f) pp.facing[p] = 1
            if (d <= budget) {
                pp.x[p] = tx; pp.y[p] = ty; budget -= d
                pp.pathPos[p] = (pp.pathPos[p] + 1).toShort()
            } else {
                pp.x[p] += dx / d * budget; pp.y[p] += dy / d * budget
                budget = 0f
            }
        }
        return pp.pathPos[p] >= pp.pathLen[p]
    }

    private fun onPathFailed(p: Int) {
        val pp = people
        val t = pp.jobTile[p]
        if (t >= 0) blacklist(p, t)
        release(p)
        pp.state[p] = S_IDLE.toByte(); pp.timer[p] = 0.5f; pp.activity[p] = A_NO_PATH.toByte()
    }

    // ======================= planner =======================

    /** True when some task needs hands now: a site without a builder, or a resource the plan still lacks. */
    private fun taskWaiting(): Boolean {
        for (b in 0 until buildings.count)
            if (buildings.alive[b] && buildings.state[b].toInt() == B_SITE && buildings.builder[b] == -1) return true
        return deficit(KIND_WOOD) > 0 || deficit(KIND_STONE) > 0 || deficit(KIND_FOOD) > 0
    }

    private fun plan() {
        val pp = people
        if (familyOn) births()
        plannerTick()
        val taskNow = taskWaiting()
        for (p in 0 until pp.count) {
            if (pp.dummy[p]) continue
            // tasks beat free gathering: drop a free trip that has not started working yet
            if (taskNow && pp.freeJob[p] && pp.state[p].toInt() == S_WALK_TO_NODE && pp.carryAmt[p].toInt() == 0) abortJob(p)
            if (pp.state[p].toInt() != S_IDLE.toInt() || pp.timer[p] > 0f) continue
            if (pp.carryAmt[p] > 0) { sendToStock(p); continue } // never leave goods in hand
            if (pp.state[p].toInt() == S_DEAD) continue
            if (needsOn && attendNeeds(p)) continue
            if (familyOn && p < realCount && isChild(p)) { wander(p); continue } // children play near the fire and do not work
            if (needsOn && foodUrgent() && assignGather(p, KIND_FOOD)) continue
            if (assignBuild(p)) continue
            val dw = deficit(KIND_WOOD); val ds = deficit(KIND_STONE)
            val order = if (ds > dw) orderStoneFirst else orderWoodFirst
            var started = false
            var wantedSomething = false
            for (k in order) {
                if (deficit(k) <= 0) continue
                wantedSomething = true
                if (assignGather(p, k)) { started = true; break }
            }
            if (started) continue
            if (needsOn && deficit(KIND_FOOD) > 0 && assignGather(p, KIND_FOOD)) continue
            if (wantedSomething) { pp.timer[p] = 2f; continue } // nothing in reach or no path: wait and say so
            if (assignFreeGather(p)) continue
            wander(p)
        }
    }

    /** No task: keep gathering for the stock (tasks may appear later). Takes the scarcer resource first, up to the cap. */
    private fun assignFreeGather(p: Int): Boolean {
        val first = if (stock[KIND_STONE] < stock[KIND_WOOD]) orderStoneFirst else orderWoodFirst
        for (k in first) {
            if (stock[k] >= stockCap()) continue
            if (assignGather(p, k, free = true)) return true
        }
        return false
    }

    private fun home(): Int {
        val f = buildings.find(bcfg.index("campfire"), true)
        if (f >= 0) return buildings.tx[f] + buildings.ty[f] * map.width
        val w = wreckIdx
        return if (w >= 0) buildings.tx[w] + buildings.w[w] / 2 + (buildings.ty[w] + buildings.h[w] / 2) * map.width else 0
    }

    private fun wander(p: Int) {
        val pp = people
        val hi = home()
        val hx = hi % map.width; val hy = hi / map.width
        val r = pcfg.wanderRadius
        for (attempt in 0 until 8) {
            val tx = hx + rng.nextInt(2 * r + 1) - r
            val ty = hy + rng.nextInt(2 * r + 1) - r
            if (!map.isWalkable(tx, ty)) continue
            if (startPath(p, tx, ty, 1, 1, false)) {
                pp.state[p] = S_WANDER.toByte(); pp.activity[p] = A_WANDER.toByte()
                return
            }
        }
        pp.timer[p] = 1f
    }

    /** True when no resource is wanted that could still be fetched, so idling is correct. */
    fun hasNothingToDo(): Boolean = deficit(KIND_WOOD) <= 0 && deficit(KIND_STONE) <= 0

    /** Hash of everything that matters, for the determinism test. */
    fun stateHash(): Long {
        var h = map.hash()
        fun mix(v: Long) { h = (h xor v) * 1099511628211L }
        mix(java.lang.Double.doubleToLongBits(worldSeconds)); mix(rng.state); mix(charRng.state)
        for (p in 0 until people.count) {
            mix(java.lang.Float.floatToIntBits(people.x[p]).toLong()); mix(java.lang.Float.floatToIntBits(people.y[p]).toLong())
            mix(people.state[p].toLong()); mix(people.carryAmt[p].toLong())
            if (p < realCount) { mix(java.lang.Float.floatToIntBits(people.food[p]).toLong()); mix(java.lang.Float.floatToIntBits(people.tired[p]).toLong()) }
            if (p < realCount) for (k in 0 until pcfg.skills.list.size) mix(people.skillXp[p * SKILL_CAP + k].toLong())
        }
        for (k in 0 until KIND_COUNT) { mix(stock[k].toLong()); mix(gathered[k].toLong()); mix(spent[k].toLong()) }
        mix(eaten.toLong()); mix(regrowCount.toLong()); mix(famRng.state)
        for (p in 0 until realCount) { mix(people.birthDay[p].toLong()); mix(people.motherId[p].toLong()); mix(java.lang.Double.doubleToLongBits(people.dueAt[p])) }
        return h
    }
}
