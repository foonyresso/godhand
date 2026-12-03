package com.godhand.android.game

import com.godhand.android.TestData
import com.godhand.android.content.ConfigException
import com.godhand.android.content.WorldConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MapTest {
    private val cfg = TestData.world

    /** A1 */
    @Test fun sameSeedSameMap() {
        val a = WorldGen.generate(cfg, 42).hash()
        val b = WorldGen.generate(cfg, 42).hash()
        val c = WorldGen.generate(cfg, 43).hash()
        assertEquals(a, b)
        assertNotEquals(a, c)
    }

    /** A2 (ground part; objects and landing are checked in ObjectsTest) */
    @Test fun groundMetricsInRangeFor50Seeds() {
        val water = listOf("deep_water", "shallow_water").map { cfg.groundIndex(it) }
        val mountain = cfg.groundIndex("mountain")
        for (seed in 1L..50L) {
            val m = WorldGen.generate(cfg, seed)
            var w = 0; var mt = 0; var walk = 0
            for (i in 0 until m.size) {
                val g = m.ground[i].toInt()
                if (g in water) w++
                if (g == mountain) mt++
                if (m.nav[i].toInt() == 1) walk++
            }
            val n = m.size.toDouble()
            assertTrue("seed $seed water ${w / n}", w / n in 0.15..0.45)
            assertTrue("seed $seed mountain ${mt / n}", mt / n in 0.05..0.15)
            assertTrue("seed $seed walkable ${walk / n}", walk / n >= 0.40)
        }
    }

    /** A8 */
    @Test fun memoryBudget() {
        fun mb(b: Long) = b / 1048576.0
        for ((side, layers) in listOf(256 to 0.5, 512 to 2.0, 1024 to 8.0, 2048 to 32.0)) {
            val l = mb(GameMap.layerBytes(side, side))
            val a = mb(GameMap.astarScratchBytes(side, side))
            val o = mb(GameMap.overviewBytes(side, side))
            println("map $side: layers %.2f MB, A* %.2f MB, overview %.2f MB".format(l, a, o))
            assertEquals(layers, l, layers * 0.1)
        }
        assertEquals(0.75, mb(GameMap.astarScratchBytes(256, 256)), 0.06)
        assertEquals(48.0, mb(GameMap.astarScratchBytes(2048, 2048)), 2.0)
        assertEquals(16.0, mb(GameMap.overviewBytes(2048, 2048)), 1.0)
    }

    @Test fun generationIsFast() {
        WorldGen.generate(cfg, 1) // warm up
        val t = System.nanoTime()
        WorldGen.generate(cfg, 2)
        val ms = (System.nanoTime() - t) / 1e6
        println("generation of 800x800: %.0f ms".format(ms))
        assertTrue("took $ms ms", ms < 1000)
    }

    /** A7 (world.json part) */
    @Test fun configValidationRejectsBadFiles() {
        val good = TestData.text("world.json")
        WorldConfig.parse(good)
        fun bad(text: String) {
            try { WorldConfig.parse(text); fail("should be rejected") } catch (_: ConfigException) {}
        }
        bad("{}")
        bad("not json")
        bad(good.replace("\"deep_water\"", "\"lava\""))
        bad(good.replace("\"amount\": 3", "\"amount\": -3"))
        bad(good.replace("\"width\": 800", "\"width\": 790"))
        bad(good.replace("\"octaves\": 4", "\"octaves\": \"four\""))
        bad(good.replace("\"landing\"", "\"landing_x\""))
    }
}

class ObjectsTest {
    private val cfg = TestData.world

    /** A2 (objects and landing part) */
    @Test fun objectMetricsAndLandingFor50Seeds() {
        val grass = cfg.groundIndex("grass"); val sand = cfg.groundIndex("sand")
        for (seed in 1L..50L) {
            val m = WorldGen.generate(cfg, seed)
            var grassN = 0; var landN = 0; var trees = 0; var boulders = 0
            for (i in 0 until m.size) {
                val g = m.ground[i].toInt()
                if (g == grass) grassN++
                if (g == grass || g == sand) landN++
                when (m.obj[i].toInt()) { 1 -> trees++; 2 -> boulders++ }
            }
            assertTrue("seed $seed trees ${trees.toDouble() / grassN}", trees.toDouble() / grassN in 0.08..0.25)
            assertTrue("seed $seed boulders ${boulders.toDouble() / landN}", boulders.toDouble() / landN in 0.005..0.02)
            assertTrue("seed $seed landing", m.landingX >= 0)
            assertEquals("seed $seed landing valid", null, Landing.check(m, m.landingX, m.landingY, cfg.landing,
                cfg.landing.minTrees / 2, cfg.landing.minBoulders / 2, cfg.landing.minBushes / 2))
            // chunk counters match the layers
            val sumTree = m.chunkNodes[1].sumOf { it.toInt() }
            assertEquals(trees, sumTree)
        }
    }

    @Test fun landingRejectsWaterAndBorder() {
        val m = WorldGen.generate(cfg, 3)
        assertTrue(Landing.check(m, 2, 2, cfg.landing) != null)
        var water = -1
        for (i in 0 until m.size) if (cfg.ground[m.ground[i].toInt()].id.endsWith("water") && i % m.width in 60..190 && i / m.width in 60..190) { water = i; break }
        if (water >= 0) assertEquals(Landing.R_WATER, Landing.check(m, water % m.width, water / m.width, cfg.landing))
    }

    @Test fun crashClearsAndScorches() {
        val m = WorldGen.generate(cfg, 4)
        val x = m.landingX; val y = m.landingY
        Landing.applyCrash(m, x, y)
        for (dy in -3..3) for (dx in -3..3) assertEquals(0, m.obj[m.idx(x + dx, y + dy)].toInt())
        val sc = cfg.groundIndex("scorched")
        for (dy in -2..2) for (dx in -2..2) assertEquals(sc, m.ground[m.idx(x + dx, y + dy)].toInt())
        assertEquals(m.chunkNodes[1].sumOf { it.toInt() }, (0 until m.size).count { m.obj[it].toInt() == 1 })
    }
}
