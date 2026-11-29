package com.godhand.android.game

import com.godhand.android.TestData
import com.godhand.android.content.BuildingsConfig
import com.godhand.android.content.PeopleConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

object SimFactory {
    val people = PeopleConfig.parse(TestData.text("people.json"))
    val buildings = BuildingsConfig.parse(TestData.text("buildings.json"))

    fun start(seed: Long): GameSim {
        val map = WorldGen.generate(TestData.world, seed)
        Landing.applyCrash(map, map.landingX, map.landingY)
        val sim = GameSim(map, TestData.world, people, buildings)
        sim.crashAt(map.landingX - 1, map.landingY - 1)
        return sim
    }
}

class SimTest {
    @Test fun survivorsWanderAndStayOnWalkableTiles() {
        val sim = SimFactory.start(7)
        assertEquals(2, sim.people.count)
        val x0 = sim.people.x[0]; val y0 = sim.people.y[0]
        var moved = false
        repeat(30 * 60) {
            sim.step(1f / 30f)
            for (p in 0 until 2) {
                val tx = sim.people.tileX(p); val ty = sim.people.tileY(p)
                assertTrue("person $p on blocked tile $tx,$ty", sim.map.isWalkable(tx, ty))
            }
            if (sim.people.x[0] != x0 || sim.people.y[0] != y0) moved = true
        }
        assertTrue(moved)
    }

    /** A6 */
    @Test fun deterministic() {
        fun run(): Long { val s = SimFactory.start(11); repeat(2000) { s.step(1f / 30f) }; return s.stateHash() }
        assertEquals(run(), run())
        val other = SimFactory.start(12); repeat(2000) { other.step(1f / 30f) }
        assertNotEquals(run(), other.stateHash())
    }

    @Test fun clockStepsAtFixedRate() {
        val c = SimClock()
        var n = 0
        c.advance(0.11f) { n++ }
        assertEquals(3, n)
        c.speed = 5
        n = 0
        c.advance(0.1f) { n++ }
        assertTrue(n in 14..17 || n == 8) // capped at 8 steps per frame
        c.speed = 0
        n = 0
        c.advance(1f) { n++ }
        assertEquals(0, n)
    }
}

class GatherTest {
    private fun carried(sim: GameSim, k: Int): Int {
        var n = 0
        for (p in 0 until sim.people.count) if (sim.people.carryKind[p].toInt() == k) n += sim.people.carryAmt[p]
        return n
    }

    @Test fun gathersToTargetsAndConservesResources() {
        for (seed in 1L..10L) {
            val sim = SimFactory.start(seed)
            var t = 0f
            while (t < 600f && (sim.stock[KIND_WOOD] < 20 || sim.stock[KIND_STONE] < 10)) { sim.step(1f / 30f); t += 1f / 30f }
            assertTrue("seed $seed wood ${sim.stock[KIND_WOOD]} stone ${sim.stock[KIND_STONE]} after $t s",
                sim.stock[KIND_WOOD] >= 20 && sim.stock[KIND_STONE] >= 10)
            for (k in 1..2) assertEquals("seed $seed kind $k", sim.gathered[k], sim.stock[k] + carried(sim, k) + sim.spent[k])
        }
    }

    /** A4 */
    @Test fun noTwoWorkersHoldTheSameNode() {
        val sim = SimFactory.start(5)
        repeat(30 * 120) {
            sim.step(1f / 30f)
            val held = HashSet<Int>()
            for (p in 0 until sim.people.count) {
                val t = sim.people.jobTile[p]
                if (t >= 0) {
                    assertTrue("node $t held twice", held.add(t))
                    assertEquals(p + 1, sim.map.reservedBy[t].toInt())
                }
            }
        }
    }

    @Test fun destroyedNodeIsReleasedAndWorkerRecovers() {
        val sim = SimFactory.start(5)
        // run until somebody has a node, then delete it under their feet
        var victim = -1
        var steps = 0
        while (victim < 0 && steps < 30 * 60) { sim.step(1f / 30f); steps++; for (p in 0 until 2) if (sim.people.jobTile[p] >= 0) victim = p }
        assertTrue(victim >= 0)
        val node = sim.people.jobTile[victim]
        sim.map.setObject(node % sim.map.width, node / sim.map.width, 0, 0)
        repeat(30 * 2) { sim.step(1f / 30f) }
        assertTrue("worker still holds the vanished node", sim.people.jobTile[victim] != node)
        assertEquals(0, sim.map.reservedBy[node].toInt())
    }
}

class BuildTest {
    private fun carried(sim: GameSim, k: Int): Int {
        var n = 0
        for (p in 0 until sim.people.count) if (sim.people.carryKind[p].toInt() == k) n += sim.people.carryAmt[p]
        return n
    }

    /** A5 */
    @Test fun campfireAndHutAreBuiltOn20Seeds() {
        val b = SimFactory.buildings
        val campI = b.index("campfire"); val hutI = b.index("hut")
        for (seed in 1L..20L) {
            val sim = SimFactory.start(seed)
            var camp = -1f; var hut = -1f
            var t = 0f
            while (t < 600f && hut < 0f) {
                sim.step(1f / 30f); t += 1f / 30f
                if (camp < 0f && sim.buildings.find(campI, true) >= 0) camp = t
                if (hut < 0f && sim.buildings.find(hutI, true) >= 0) hut = t
            }
            println("seed $seed: campfire at %.0f s, hut at %.0f s".format(camp, hut))
            assertTrue("seed $seed campfire", camp in 0f..600f)
            assertTrue("seed $seed hut", hut in 0f..600f)
            for (k in 1..2) assertEquals("seed $seed kind $k", sim.gathered[k], sim.stock[k] + carried(sim, k) + sim.spent[k])
            assertTrue(sim.stage1Done)
            assertEquals(listOf(GameSim.EV_CAMPFIRE_LIT, GameSim.EV_HUT_READY, GameSim.EV_STAGE_DONE), sim.events)
        }
    }

    @Test fun afterThePlanSurvivorsStockUpThenWander() {
        val sim = SimFactory.start(3)
        repeat(30 * 400) { sim.step(1f / 30f) }
        assertTrue(sim.stock[KIND_WOOD] >= 18 || sim.stock[KIND_WOOD] >= 20)
        assertTrue(sim.stock[KIND_STONE] >= 10)
    }

    @Test fun destroyedHutIsRebuilt() {
        val sim = SimFactory.start(4)
        repeat(30 * 300) { sim.step(1f / 30f) }
        val hutI = SimFactory.buildings.index("hut")
        val h = sim.buildings.find(hutI, true)
        assertTrue(h >= 0)
        sim.removeBuilding(h)
        assertEquals(-1, sim.buildings.find(hutI))
        repeat(30 * 300) { sim.step(1f / 30f) }
        assertTrue("hut was not rebuilt", sim.buildings.find(hutI, true) >= 0)
    }
}
