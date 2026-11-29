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
            S_WANDER -> if (follow(p, dt)) toIdle(p, rng.range(pcfg.wanderPauseMin.toFloat(), pcfg.wanderPauseMax.toFloat()))
            S_WALK_TO_NODE -> {
                if (!nodeAlive(p)) { abortJob(p); return }
                if (time - pp.reservedSince[p] > pcfg.reservationTimeout) { abortJob(p); return }
                if (follow(p, dt)) {
                    if (pp.state[p].toInt() != S_WALK_TO_NODE) return // path failed inside follow
                    pp.state[p] = S_WORK_NODE.toByte(); pp.timer[p] = 0f
                    pp.activity[p] = (if (nodeKind(pp.jobTile[p]) == KIND_WOOD) A_CHOP else A_BREAK).toByte()
                }
            }
            S_WORK_NODE -> work(p, dt)
            S_WALK_TO_STOCK -> if (follow(p, dt) && pp.state[p].toInt() == S_WALK_TO_STOCK) {
                pp.state[p] = S_DEPOSIT.toByte(); pp.timer[p] = 0.3f
            }
            S_DEPOSIT -> { pp.timer[p] -= dt; if (pp.timer[p] <= 0f) deposit(p) }
        }
    }

    private fun toIdle(p: Int, pause: Float) {
        people.state[p] = S_IDLE.toByte(); people.timer[p] = pause; people.activity[p] = A_IDLE.toByte()
    }

    // ======================= gathering =======================

    private fun kindOfResource(res: String) = when (res) { "wood" -> KIND_WOOD; "stone" -> KIND_STONE; else -> KIND_NONE }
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
        pp.timer[p] += dt
        while (pp.timer[p] >= def.secondsPerUnit && map.objAmt[t] > 0 && pp.carryAmt[p] < pcfg.carry) {
            pp.timer[p] -= def.secondsPerUnit.toFloat()
            map.objAmt[t] = (map.objAmt[t] - 1).toByte()
            pp.carryKind[p] = kindOfResource(def.resource).toByte()
            pp.carryAmt[p] = (pp.carryAmt[p] + 1).toByte()
            gathered[pp.carryKind[p].toInt()]++
        }
        if (map.objAmt[t].toInt() <= 0) {
            map.setObject(t % map.width, t / map.width, 0, 0)
            release(p)
            sendToStock(p)
        } else if (pp.carryAmt[p] >= pcfg.carry) {
            sendToStock(p) // the node stays reserved: this person comes back for the rest
        }
    }

    private fun sendToStock(p: Int) {
        val pp = people
        val w = wreckIdx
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
        val kind = pp.carryKind[p].toInt()
        pp.carryAmt[p] = 0; pp.carryKind[p] = 0
        // keep working the same node if it still exists and the stock is still short
        if (nodeAlive(p) && deficit(kind) > 0) {
            val t = pp.jobTile[p]
            if (startPath(p, t % map.width, t / map.width, 1, 1, true)) {
                pp.state[p] = S_WALK_TO_NODE.toByte()
                pp.activity[p] = (if (kind == KIND_WOOD) A_TO_TREE else A_TO_BOULDER).toByte()
                return
            }
        }
        release(p)
        toIdle(p, pcfg.pause.toFloat())
    }

    /** What the settlement still wants, per kind: first unbuilt plan entry, then the stock targets. */
    fun needed(kind: Int): Int = if (kind == KIND_WOOD) pcfg.stockWood else if (kind == KIND_STONE) pcfg.stockStone else 0

    /** Wanted - in stock - already on the way (carried, or about to be taken from a reserved node). */
    fun deficit(kind: Int): Int {
        var inflight = 0
        val pp = people
        for (p in 0 until pp.count) {
            if (pp.dummy[p]) continue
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

    private fun blacklisted(p: Int, tile: Int) = people.blackTile[p] == tile && time < people.blackUntil[p]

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
    private fun assignGather(p: Int, kind: Int): Boolean {
        val pp = people
        val objType = if (kind == KIND_WOOD) world.objectIndex("tree") else world.objectIndex("boulder")
        repeat(3) {
            val node = findNode(p, objType)
            if (node < 0) { pp.activity[p] = A_NO_NODES.toByte(); return false }
            pp.jobTile[p] = node
            map.reservedBy[node] = (p + 1).toShort()
            pp.reservedSince[p] = time
            if (startPath(p, node % map.width, node / map.width, 1, 1, true)) {
                pp.state[p] = S_WALK_TO_NODE.toByte()
                pp.activity[p] = (if (kind == KIND_WOOD) A_TO_TREE else A_TO_BOULDER).toByte()
                return true
            }
            release(p)
            pp.blackTile[p] = node; pp.blackUntil[p] = time + pcfg.blacklistSeconds.toFloat()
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
        val t = pp.jobTile[p]
        if (t >= 0) { pp.blackTile[p] = t; pp.blackUntil[p] = time + pcfg.blacklistSeconds.toFloat() }
        release(p)
        pp.state[p] = S_IDLE.toByte(); pp.timer[p] = 0.5f; pp.activity[p] = A_NO_PATH.toByte()
    }

    // ======================= planner =======================

    private fun plan() {
        val pp = people
        for (p in 0 until pp.count) {
            if (pp.dummy[p] || pp.state[p].toInt() != S_IDLE.toInt() || pp.timer[p] > 0f) continue
            if (pp.carryAmt[p] > 0) { sendToStock(p); continue } // never leave goods in hand
            val dw = deficit(KIND_WOOD); val ds = deficit(KIND_STONE)
            val order = if (ds > dw) intArrayOf(KIND_STONE, KIND_WOOD) else intArrayOf(KIND_WOOD, KIND_STONE)
            var started = false
            var wantedSomething = false
            for (k in order) {
                if (deficit(k) <= 0) continue
                wantedSomething = true
                if (assignGather(p, k)) { started = true; break }
            }
            if (started) continue
            if (wantedSomething) { pp.timer[p] = 2f; continue } // nothing in reach or no path: wait and say so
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
