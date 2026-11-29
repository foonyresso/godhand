package com.godhand.android.game

import com.godhand.android.content.BuildingsConfig
import com.godhand.android.content.PeopleConfig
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
    val stock = IntArray(3)       // index = KIND_*
    val gathered = IntArray(3)    // everything ever taken out of nodes
    val spent = IntArray(3)       // everything paid for buildings
    var time = 0f
    private var plannerAcc = 0f

    val wreckIdx get() = buildings.find(0)

    /** Place the wreck with its top-left tile at (tx, ty) and spawn the two survivors below it. */
    fun crashAt(tx: Int, ty: Int) {
        addBuilding(0, tx, ty, B_DONE)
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
        return p
    }

    fun nameOf(p: Int): String =
        (if (people.sex[p].toInt() == 0) pcfg.maleNames else pcfg.femaleNames)[people.nameIdx[p].toInt() % (if (people.sex[p].toInt() == 0) pcfg.maleNames.size else pcfg.femaleNames.size)]

    // ======================= step =======================

    fun step(dt: Float) {
        time += dt
        val pp = people
        for (p in 0 until pp.count) { pp.prevX[p] = pp.x[p]; pp.prevY[p] = pp.y[p] }
        for (p in 0 until pp.count) if (!pp.dummy[p]) updatePerson(p, dt)
        plannerAcc += dt
        if (plannerAcc >= pcfg.plannerInterval) { plannerAcc -= pcfg.plannerInterval.toFloat(); plan() }
    }

    private fun updatePerson(p: Int, dt: Float) {
        val pp = people
        when (pp.state[p].toInt()) {
            S_IDLE -> if (pp.timer[p] > 0f) pp.timer[p] -= dt
            S_WANDER -> if (follow(p, dt)) { pp.state[p] = S_IDLE.toByte(); pp.timer[p] = rng.range(pcfg.wanderPauseMin.toFloat(), pcfg.wanderPauseMax.toFloat()); pp.activity[p] = A_IDLE.toByte() }
        }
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
        var budget = (pcfg.speedTiles * TILE * dt).toFloat()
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
        pp.state[p] = S_IDLE.toByte(); pp.timer[p] = 0.5f; pp.activity[p] = A_NO_PATH.toByte()
    }

    // ======================= planner =======================

    private fun plan() {
        val pp = people
        for (p in 0 until pp.count) {
            if (pp.dummy[p] || pp.state[p].toInt() != S_IDLE || pp.timer[p] > 0f) continue
            wander(p)
        }
    }

    private fun home(): Int {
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

    /** Hash of everything that matters, for the determinism test. */
    fun stateHash(): Long {
        var h = map.hash()
        fun mix(v: Long) { h = (h xor v) * 1099511628211L }
        for (p in 0 until people.count) {
            mix(java.lang.Float.floatToIntBits(people.x[p]).toLong()); mix(java.lang.Float.floatToIntBits(people.y[p]).toLong())
            mix(people.state[p].toLong()); mix(people.carryAmt[p].toLong())
        }
        for (k in 0..2) { mix(stock[k].toLong()); mix(gathered[k].toLong()); mix(spent[k].toLong()) }
        return h
    }
}
