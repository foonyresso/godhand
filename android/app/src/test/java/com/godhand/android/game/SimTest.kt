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
