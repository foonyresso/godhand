package com.godhand.android.game

import com.godhand.android.content.WorldConfig

/** Map generator. Ground only for now; trees, boulders and the landing spot come in step 1d. */
object WorldGen {
    /**
     * Ground, then objects, then the landing search. If no valid landing exists the rules are widened once
     * (half the trees and boulders); if still nothing, the next seed is used. [GameMap.seed] is the seed actually used.
     */
    fun generate(cfg: WorldConfig, seed: Long): GameMap {
        var s = seed
        for (attempt in 0 until 50) {
            val map = GameMap(cfg, s)
            generateGround(map)
            map.recomputeAllNav()
            generateObjects(map)
            var i = Landing.find(map, 0)
            if (i < 0) i = Landing.find(map, 0, cfg.landing.minTrees / 2, cfg.landing.minBoulders / 2, cfg.landing.minBushes / 2)
            if (i >= 0) { map.landingX = i % map.width; map.landingY = i / map.width; return map }
            s++
        }
        throw IllegalStateException("no valid landing for seeds $seed..$s")
    }

    /** A new random good place for the "random good place" button. [n] is the press counter. */
    fun randomLanding(map: GameMap, n: Int): Int = Landing.find(map, n + 1)

    private fun generateObjects(map: GameMap) {
        val cfg = map.cfg
        val g = cfg.gen
        val w = map.width; val h = map.height; val n = map.size
        val grass = cfg.groundIndex("grass").toByte()
        val sand = cfg.groundIndex("sand").toByte()
        val mountain = cfg.groundIndex("mountain").toByte()
        val tree = cfg.objectIndex("tree")
        val boulder = cfg.objectIndex("boulder")
        val sF = seedInt(map.seed, 3); val sM = seedInt(map.seed, 4); val sR = seedInt(map.seed, 5); val sH = seedInt(map.seed, 6)
        // trees: clustered noise plus moisture plus a little per-tile chance, top share of grass tiles
        val score = FloatArray(n)
        var cnt = 0
        val tmp = FloatArray(n)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (map.ground[i] != grass) continue
            val forest = Noise.fbm(x / 14f, y / 14f, sF, 3)
            val moist = Noise.fbm(x / 40f, y / 40f, sM, 3)
            val s = forest * 0.6f + moist * 0.15f + Noise.rand01(x, y, sH) * 0.25f
            score[i] = s
            tmp[cnt++] = s
        }
        val treeT = quantile(tmp, cnt, 1.0 - g.forestDensity)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (map.ground[i] == grass && score[i] >= treeT) map.setObject(x, y, tree, cfg.objects[tree - 1].amount)
        }
        // boulders: land tiles, more near mountains; top share of land tiles
        val prox = FloatArray(n)
        val r = 5
        for (y in 0 until h) for (x in 0 until w) {
            if (map.ground[y * w + x] != mountain) continue
            for (dy in -r..r) for (dx in -r..r) {
                val nx = x + dx; val ny = y + dy
                if (map.inside(nx, ny)) prox[ny * w + nx] += 1f
            }
        }
        cnt = 0
        val bs = FloatArray(n)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val gi = map.ground[i]
            if ((gi != grass && gi != sand) || map.obj[i].toInt() != 0) continue
            val s = minOf(prox[i] / 40f, 1f) * 0.4f + Noise.fbm(x / 10f, y / 10f, sR, 2) * 0.2f + Noise.rand01(x, y, sH + 1) * 0.4f
            bs[i] = s
            tmp[cnt++] = s
        }
        val landTiles = (0 until n).count { map.ground[it] == grass || map.ground[it] == sand }
        val boulderT = quantile(tmp, cnt, 1.0 - g.boulderDensity * landTiles / maxOf(cnt, 1))
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val gi = map.ground[i]
            if ((gi == grass || gi == sand) && map.obj[i].toInt() == 0 && bs[i] >= boulderT && bs[i] > 0f)
                map.setObject(x, y, boulder, cfg.objects[boulder - 1].amount)
        }
        generateBushes(map, sH)
    }

    /** Berry bushes: patches on free grass, a small share of the grass tiles. Placed after trees and boulders, so those stay as they were. */
    private fun generateBushes(map: GameMap, salt: Int) {
        val cfg = map.cfg
        val bush = cfg.objectIndex("bush")
        if (cfg.gen.bushDensity <= 0.0 || bush <= 0) return
        val grass = cfg.groundIndex("grass").toByte()
        val w = map.width; val h = map.height
        val sB = seedInt(map.seed, 7)
        val score = FloatArray(map.size)
        val tmp = FloatArray(map.size)
        var cnt = 0
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (map.ground[i] != grass || map.obj[i].toInt() != 0) continue
            val s = Noise.fbm(x / 9f, y / 9f, sB, 2) * 0.7f + Noise.rand01(x, y, salt + 2) * 0.3f
            score[i] = s
            tmp[cnt++] = s
        }
        val t = quantile(tmp, cnt, 1.0 - cfg.gen.bushDensity)
        for (i in 0 until map.size) {
            if (map.ground[i] == grass && map.obj[i].toInt() == 0 && score[i] > 0f && score[i] >= t)
                map.setObject(i % w, i / w, bush, cfg.objects[bush - 1].amount)
        }
    }

    private fun seedInt(seed: Long, salt: Int) = (seed xor (seed ushr 32)).toInt() * 31 + salt * 7919

    /** Value at rank share [q] (0..1) of a sorted copy: the threshold that leaves share q below it. */
    private fun quantile(values: FloatArray, count: Int, q: Double): Float {
        if (count == 0) return Float.NEGATIVE_INFINITY
        val copy = values.copyOf(count)
        copy.sort()
        val k = (q * count).toInt().coerceIn(0, count - 1)
        return copy[k]
    }

    private fun generateGround(map: GameMap) {
        val cfg = map.cfg
        val g = cfg.gen
        val w = map.width
        val h = map.height
        val n = map.size
        val sElev = seedInt(map.seed, 1)
        val sRock = seedInt(map.seed, 2)
        val elev = FloatArray(n)
        val rockScore = FloatArray(n)
        val sc = g.scale.toFloat()
        for (y in 0 until h) for (x in 0 until w) {
            val dx = (x + 0.5f) / w * 2f - 1f
            val dy = (y + 0.5f) / h * 2f - 1f
            val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat() / 1.4142135f
            val base = Noise.fbm(x / sc, y / sc, sElev, g.octaves)
            // radial falloff: water around the border, so the playable land is one blob
            val e = base - g.falloff.toFloat() * dist * dist * 1.5f
            elev[y * w + x] = e
            rockScore[y * w + x] = Noise.fbm(x / sc * 1.3f, y / sc * 1.3f, sRock, g.octaves) * 0.6f + e * 0.4f
        }
        val deep = cfg.groundIndex("deep_water").toByte()
        val shallow = cfg.groundIndex("shallow_water").toByte()
        val sand = cfg.groundIndex("sand").toByte()
        val grass = cfg.groundIndex("grass").toByte()
        val mountain = cfg.groundIndex("mountain").toByte()

        val waterT = quantile(elev, n, g.waterLevel)
        val deepT = quantile(elev, n, g.waterLevel * g.deepShare)
        val sandT = quantile(elev, n, g.waterLevel + g.sandShare)
        for (i in 0 until n) {
            val e = elev[i]
            map.ground[i] = when {
                e < deepT -> deep
                e < waterT -> shallow
                e < sandT -> sand
                else -> grass
            }
        }
        // mountains: highest rock score among dry land, exactly mountainShare of all tiles
        val land = FloatArray(n)
        var cnt = 0
        for (i in 0 until n) if (map.ground[i] == grass) land[cnt++] = rockScore[i]
        val mountainT = quantile(land, cnt, 1.0 - g.mountainShare * n / cnt)
        for (i in 0 until n) if (map.ground[i] == grass && rockScore[i] >= mountainT) map.ground[i] = mountain
    }
}
