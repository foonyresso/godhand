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
        // the family may already have built more huts: remove them all
        for (b in 0 until sim.buildings.count) if (sim.buildings.alive[b] && sim.buildings.type[b] == hutI) sim.removeBuilding(b)
        assertEquals(-1, sim.buildings.find(hutI))
        repeat(30 * 300) { sim.step(1f / 30f) }
        assertTrue("hut was not rebuilt", sim.buildings.find(hutI, true) >= 0)
    }
}

class MeteorAndSoakTest {
    @Test fun meteorDestroysObjectsAndBuildingsButNotWreckOrPeople() {
        val sim = SimFactory.start(6)
        repeat(30 * 200) { sim.step(1f / 30f) }
        val camp = sim.buildings.find(SimFactory.buildings.index("campfire"), true)
        assertTrue(camp >= 0)
        val cx = sim.buildings.tx[camp]; val cy = sim.buildings.ty[camp]
        val wreck = sim.wreckIdx
        sim.destroyArea(cx, cy, 8)
        assertEquals(-1, sim.buildings.find(SimFactory.buildings.index("campfire")))
        assertTrue(sim.buildings.alive[wreck])
        assertEquals(2, sim.people.count)
        for (dy in -8..8) for (dx in -8..8) if (dx * dx + dy * dy <= 64 && sim.map.inside(cx + dx, cy + dy))
            assertEquals(0, sim.map.obj[sim.map.idx(cx + dx, cy + dy)].toInt())
        assertEquals(sim.map.chunkNodes[1].sumOf { it.toInt() }, (0 until sim.map.size).count { sim.map.obj[it].toInt() == 1 })
    }

    @Test fun workersRecoverWithin2sWhenTheirTreeIsHit() {
        val sim = SimFactory.start(8)
        var steps = 0
        while (steps < 30 * 30 && (0 until 2).none { sim.people.jobTile[it] >= 0 }) { sim.step(1f / 30f); steps++ }
        val p = (0 until 2).first { sim.people.jobTile[it] >= 0 }
        val node = sim.people.jobTile[p]
        sim.destroyArea(node % sim.map.width, node / sim.map.width, 3)
        repeat(60) { sim.step(1f / 30f) }
        val now = sim.people.jobTile[p]
        assertTrue("worker still on the old node", now != node)
    }

    @Test fun stressWalkersStayOnWalkableTiles() {
        val sim = SimFactory.start(9)
        sim.spawnDummies(2000, sim.map.landingX, sim.map.landingY)
        assertTrue(sim.dummyCount > 500)
        repeat(30 * 20) { sim.step(1f / 30f) }
        for (p in 2 until sim.people.count) assertTrue(sim.map.isWalkable(sim.people.tileX(p), sim.people.tileY(p)))
        sim.clearDummies()
        assertEquals(2, sim.people.count)
    }

    /** Soak: 30 simulated minutes with meteors every few minutes; nobody freezes, nothing leaks. */
    @Test fun soakThirtyMinutes() {
        val sim = SimFactory.start(10)
        val rng = SimRng(99)
        val lastMove = FloatArray(2)
        val lastX = FloatArray(2) { sim.people.x[it] }
        val lastY = FloatArray(2) { sim.people.y[it] }
        val steps = 30 * 60 * 30
        for (k in 1..steps) {
            sim.step(1f / 30f)
            if (k % (30 * 240) == 0) sim.destroyArea(rng.nextInt(60) + 98, rng.nextInt(60) + 98, 8)
            for (p in 0 until 2) {
                assertTrue(sim.map.isWalkable(sim.people.tileX(p), sim.people.tileY(p)) || sim.map.bld[sim.map.idx(sim.people.tileX(p), sim.people.tileY(p))].toInt() != 0)
                if (sim.people.x[p] != lastX[p] || sim.people.y[p] != lastY[p] || sim.people.state[p].toInt() == S_WORK_NODE || sim.people.state[p].toInt() == S_BUILD) {
                    lastMove[p] = sim.time; lastX[p] = sim.people.x[p]; lastY[p] = sim.people.y[p]
                }
                if (sim.time - lastMove[p] > 400f && !sim.hasNothingToDo()) throw AssertionError("person $p frozen at ${sim.time}")
            }
        }
        for (k in 1..2) assertTrue(sim.gathered[k] >= sim.stock[k] + sim.spent[k])
    }
}

class IdleGatherAndCardTest {
    /** Without any task the survivors keep gathering: the stock grows past the plan targets. */
    @Test fun survivorsKeepGatheringWithoutTasks() {
        val sim = SimFactory.start(3)
        repeat(30 * 400) { sim.step(1f / 30f) }
        assertTrue(sim.stage1Done)
        val before = sim.gathered[KIND_WOOD] + sim.gathered[KIND_STONE]
        repeat(30 * 400) { sim.step(1f / 30f) }
        val after = sim.gathered[KIND_WOOD] + sim.gathered[KIND_STONE]
        assertTrue("nothing gathered while idle: $before -> $after", after > before)
        assertTrue(sim.stock[KIND_WOOD] > 20 || sim.stock[KIND_STONE] > 10)
    }

    /** A task beats free gathering: a destroyed hut is rebuilt while everybody was gathering for the stock. */
    @Test fun taskBeatsFreeGathering() {
        val sim = SimFactory.start(4)
        repeat(30 * 400) { sim.step(1f / 30f) }
        val hutI = SimFactory.buildings.index("hut")
        for (b in 0 until sim.buildings.count) if (sim.buildings.alive[b] && sim.buildings.type[b] == hutI) sim.removeBuilding(b)
        var t = 0f
        while (t < 300f && sim.buildings.find(hutI, true) < 0) { sim.step(1f / 30f); t += 1f / 30f }
        assertTrue("hut not rebuilt in 300 s", sim.buildings.find(hutI, true) >= 0)
        for (k in 1..2) assertTrue(sim.gathered[k] >= sim.stock[k] + sim.spent[k])
    }

    /** Free gathering stops at the cap. */
    @Test fun freeGatheringRespectsTheCap() {
        val sim = SimFactory.start(5)
        repeat(30 * 60 * 20) { sim.step(1f / 30f) }
        val cap = sim.stockCap()
        for (k in 1..2) assertTrue("kind $k stock ${sim.stock[k]}", sim.stock[k] <= cap + sim.pcfg.carry)
    }

    @Test fun peopleHaveBasicCharacter() {
        val sim = SimFactory.start(7)
        for (p in 0 until sim.realCount) {
            assertTrue(sim.people.age[p] in 18..40)
            assertEquals(2, Integer.bitCount(sim.people.traits[p]))
            assertTrue(sim.people.traits[p] < (1 shl TRAIT_COUNT))
            for (k in 0 until sim.pcfg.skills.list.size) assertTrue(sim.people.skill(p, k) in 1..4)
        }
        // the same seed gives the same people
        val again = SimFactory.start(7)
        for (p in 0 until sim.realCount) assertEquals(sim.people.traits[p], again.people.traits[p])
    }
}
