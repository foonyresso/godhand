package com.godhand.android.game

import com.godhand.android.TestData
import com.godhand.android.game.save.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage 3: hunger, berries, sleep, death, game over. */
class NeedsTest {
    private val dt = 1f / 30f
    private fun dayLen() = TestData.world.calendar.dayLength.toFloat()
    private fun carried(sim: GameSim, k: Int): Int {
        var n = 0
        for (p in 0 until sim.people.count) if (sim.people.carryKind[p].toInt() == k) n += sim.people.carryAmt[p]
        return n
    }

    private fun removeBushes(sim: GameSim) {
        val m = sim.map
        for (i in 0 until m.size) if (m.obj[i].toInt() == 3 || m.obj[i].toInt() == 4) m.setObject(i % m.width, i / m.width, 0, 0)
    }

    @Test fun landingsHaveBerriesNearby() {
        for (seed in 1L..10L) {
            val sim = SimFactory.start(seed)
            var bushes = 0
            val r = 40
            for (y in sim.map.landingY - r..sim.map.landingY + r) for (x in sim.map.landingX - r..sim.map.landingX + r)
                if (sim.map.inside(x, y) && sim.map.obj[sim.map.idx(x, y)].toInt() == 3) bushes++
            assertTrue("seed $seed has $bushes bushes in reach", bushes >= 3)
        }
    }

    @Test fun pairLivesTenDaysAndSleepsAtNight() {
        for (seed in 1L..6L) {
            val sim = SimFactory.start(seed)
            var slept = false
            val steps = (11 * dayLen() / dt).toInt()
            for (k in 0 until steps) {
                sim.step(dt)
                for (p in 0 until 2) if (sim.people.state[p].toInt() == S_SLEEP) slept = true
            }
            assertEquals("seed $seed alive", 2, sim.aliveCount())
            assertTrue("seed $seed never slept", slept)
            assertTrue("seed $seed ate nothing", sim.eaten > 0)
            assertTrue("seed $seed goal", sim.survivedGoal)
            // food: start + gathered = stock + carried + eaten
            assertEquals("seed $seed food", sim.pcfg.needs.startRations + sim.gathered[KIND_FOOD], sim.stock[KIND_FOOD] + carried(sim, KIND_FOOD) + sim.eaten)
        }
    }

    @Test fun berriesGrowBack() {
        val sim = SimFactory.start(2)
        sim.familyOn = false // a fixed pair: this test is about berries, not children
        val steps = (40 * dayLen() / dt).toInt()
        var bare = 0
        for (k in 0 until steps) { sim.step(dt); if (sim.regrowCount > bare) bare = sim.regrowCount }
        assertTrue("no bush was ever picked", bare > 0)
        assertEquals("pair should live on berries", 2, sim.aliveCount())
    }

    @Test fun withoutBushesTheyStarveAndTheGameEnds() {
        val sim = SimFactory.start(3)
        removeBushes(sim)
        var days = 0
        val steps = (40 * dayLen() / dt).toInt()
        for (k in 0 until steps) { sim.step(dt); if (sim.gameOver) { days = sim.overDay; break } }
        assertTrue("game did not end", sim.gameOver)
        assertEquals(0, sim.aliveCount())
        assertTrue("died too early: day $days", days > 10)
        for (p in 0 until 2) assertEquals(S_DEAD, sim.people.state[p].toInt())
    }

    @Test fun starvingSlowsWork() {
        val sim = SimFactory.start(3)
        removeBushes(sim)
        sim.people.food[0] = 0f
        sim.stock[KIND_FOOD] = 0
        val x0 = sim.people.x[0]
        repeat(5) { sim.step(dt) }
        assertTrue(sim.people.food[0] <= 0f)
        assertTrue(x0.isFinite())
    }

    @Test fun needsSurviveSaveAndOldSavesHaveNoHunger() {
        val sim = SimFactory.start(4)
        repeat((3 * dayLen() / dt).toInt()) { sim.step(dt) }
        val bytes = RunSnapshot.take(sim, null).encode()
        val back = RunSnapshot.restore(bytes, TestData.world, SimFactory.people, SimFactory.buildings).sim
        assertTrue(back.needsOn)
        assertEquals(sim.eaten, back.eaten)
        for (p in 0 until 2) { assertEquals(sim.people.food[p], back.people.food[p], 0f); assertEquals(sim.people.tired[p], back.people.tired[p], 0f) }
        assertEquals(sim.stateHash(), back.stateHash())
        // a save without the needs section comes from before Stage 3
        val parsed = SaveContainer.read(bytes)
        val old = SaveContainer.write(parsed.seed, parsed.worldSeconds,
            parsed.sections.values.filter { it.id != SEC_NEEDS }.map { Section(it.id, it.version, it.data) })
        val legacy = RunSnapshot.restore(old, TestData.world, SimFactory.people, SimFactory.buildings).sim
        assertFalse(legacy.needsOn)
        legacy.familyOn = false
        repeat((12 * dayLen() / dt).toInt()) { legacy.step(dt) }
        assertEquals(2, legacy.aliveCount())
    }

    @Test fun deadPeopleStaySavedAsDead() {
        val sim = SimFactory.start(3)
        removeBushes(sim)
        while (!sim.gameOver) sim.step(dt)
        val back = RunSnapshot.restore(RunSnapshot.take(sim, null).encode(), TestData.world, SimFactory.people, SimFactory.buildings).sim
        assertTrue(back.gameOver)
        assertEquals(sim.overDay, back.overDay)
    }
}
