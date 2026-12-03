package com.godhand.android.game

import com.godhand.android.content.LandingRules

/** Landing site rules: grass, away from the border, and enough trees and boulders reachable nearby. */
object Landing {
    const val CLEAR_RADIUS = 3 // trees and boulders within this many tiles vanish at the crash
    const val SCORCH_RADIUS = 2

    /** Reason codes; the UI maps them to Ukrainian text. */
    const val OK = ""
    const val R_WATER = "water"
    const val R_MOUNTAIN = "mountain"
    const val R_BORDER = "border"
    const val R_ROUGH = "rough"
    const val R_TREES = "few_trees"
    const val R_BOULDERS = "few_boulders"
    const val R_BUSHES = "few_bushes"
    const val R_ENCLOSED = "enclosed"

    /**
     * null = ok, else a reason code. Objects inside the cleared radius do not count (they will be removed),
     * the others count only if a flood fill over walkable tiles reaches a tile next to them.
     */
    fun check(map: GameMap, x: Int, y: Int, rules: LandingRules, minTrees: Int = rules.minTrees, minBoulders: Int = rules.minBoulders, minBushes: Int = rules.minBushes): String? {
        if (!map.inside(x, y)) return R_BORDER
        val cfg = map.cfg
        val g = cfg.ground[map.ground[map.idx(x, y)].toInt()].id
        when (g) {
            "deep_water", "shallow_water" -> return R_WATER
            "mountain" -> return R_MOUNTAIN
        }
        if (minOf(x, y, map.width - 1 - x, map.height - 1 - y) < rules.minBorderDistance) return R_BORDER
        // the wreck and the camp need dry, flat ground around the centre
        for (dy in -SCORCH_RADIUS..SCORCH_RADIUS) for (dx in -SCORCH_RADIUS..SCORCH_RADIUS) {
            val gi = map.ground[map.idx(x + dx, y + dy)].toInt()
            if (!cfg.ground[gi].walkable) return R_ROUGH
        }
        val r = rules.radius
        val side = 2 * r + 3
        val seen = BooleanArray(side * side)
        val counted = BooleanArray(side * side)
        val queue = IntArray(side * side)
        var qh = 0; var qt = 0
        fun local(tx: Int, ty: Int) = (ty - (y - r - 1)) * side + (tx - (x - r - 1))
        fun open(tx: Int, ty: Int): Boolean {
            if (!map.inside(tx, ty)) return false
            val i = map.idx(tx, ty)
            if (!cfg.ground[map.ground[i].toInt()].walkable) return false
            if (map.bld[i].toInt() != 0) return false
            val inClear = maxOf(Math.abs(tx - x), Math.abs(ty - y)) <= CLEAR_RADIUS
            return inClear || map.obj[i].toInt() == 0
        }
        seen[local(x, y)] = true; queue[qt++] = local(x, y)
        var trees = 0; var boulders = 0
        val treeId = cfg.objectIndex("tree")
        val boulderId = cfg.objectIndex("boulder")
        val bushId = cfg.objectIndex("bush")
        var bushes = 0
        while (qh < qt) {
            val q = queue[qh++]
            val tx = q % side + (x - r - 1)
            val ty = q / side + (y - r - 1)
            for (dy in -1..1) for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val nx = tx + dx; val ny = ty + dy
                if (!map.inside(nx, ny)) continue
                if (maxOf(Math.abs(nx - x), Math.abs(ny - y)) > r) continue
                val li = local(nx, ny)
                if (open(nx, ny)) {
                    if (!seen[li]) { seen[li] = true; queue[qt++] = li }
                } else if (!counted[li]) {
                    val o = map.obj[map.idx(nx, ny)].toInt()
                    if (o != 0 && maxOf(Math.abs(nx - x), Math.abs(ny - y)) > CLEAR_RADIUS) {
                        counted[li] = true
                        if (o == treeId) trees++ else if (o == boulderId) boulders++ else if (o == bushId) bushes++
                    }
                }
            }
        }
        if (qt < 40) return R_ENCLOSED
        if (trees < minTrees) return R_TREES
        if (boulders < minBoulders) return R_BOULDERS
        if (bushes < minBushes) return R_BUSHES
        return null
    }

    /** First valid tile scanning the whole map from a start derived from [salt]; -1 if there is none. */
    fun find(
        map: GameMap, salt: Int, minTrees: Int = map.cfg.landing.minTrees, minBoulders: Int = map.cfg.landing.minBoulders,
        minBushes: Int = map.cfg.landing.minBushes,
    ): Int {
        val n = map.size
        val start = ((Noise.hash(salt, 7, map.seed.toInt()) ushr 1) % n)
        for (k in 0 until n) {
            val i = (start + k) % n
            val x = i % map.width; val y = i / map.width
            if (map.ground[i].toInt() != map.cfg.groundIndex("grass")) continue
            if (check(map, x, y, map.cfg.landing, minTrees, minBoulders, minBushes) == null) return i
        }
        return -1
    }

    /** The crash: clears objects within 3 tiles, scorches the ground within 2 tiles. */
    fun applyCrash(map: GameMap, x: Int, y: Int) {
        val scorched = map.cfg.groundIndex("scorched").toByte()
        for (dy in -CLEAR_RADIUS..CLEAR_RADIUS) for (dx in -CLEAR_RADIUS..CLEAR_RADIUS) {
            val tx = x + dx; val ty = y + dy
            if (!map.inside(tx, ty)) continue
            val i = map.idx(tx, ty)
            if (map.obj[i].toInt() != 0) map.setObject(tx, ty, 0, 0)
            if (Math.abs(dx) <= SCORCH_RADIUS && Math.abs(dy) <= SCORCH_RADIUS &&
                map.cfg.ground[map.ground[i].toInt()].walkable) { map.ground[i] = scorched; map.recomputeNav(i) }
        }
        map.navVersion++
    }
}
