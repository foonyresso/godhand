package com.godhand.android.game

import com.godhand.android.content.WorldConfig

/** Map generator. Ground only for now; trees, boulders and the landing spot come in step 1d. */
object WorldGen {
    fun generate(cfg: WorldConfig, seed: Long): GameMap {
        val map = GameMap(cfg, seed)
        generateGround(map)
        map.recomputeAllNav()
        return map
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
