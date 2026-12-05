package com.godhand.android.game

import com.godhand.android.TestData
import com.godhand.android.game.save.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage 4: children, ageing, housing, the Book of births. */
class FamilyTest {
    private val dt = 1f / 30f
    private fun dayLen() = TestData.world.calendar.dayLength.toFloat()
    private fun run(sim: GameSim, days: Int, until: (GameSim) -> Boolean = { false }) {
        val steps = (days * dayLen() / dt).toInt()
        for (k in 0 until steps) { sim.step(dt); if (sim.gameOver || until(sim)) return }
    }

    @Test fun foundersGetBirthDaysFromTheirAge() {
        val sim = SimFactory.start(1)
        for (p in 0 until 2) assertEquals(sim.people.age[p].toInt(), sim.ageYears(p))
        assertFalse(sim.isChild(0))
    }

    @Test fun aChildIsBornAndTheBookIsCorrect() {
        for (seed in 1L..4L) {
            val sim = SimFactory.start(seed)
            run(sim, 60) { it.realCount > 2 }
            assertTrue("seed $seed: no child in 60 days", sim.realCount > 2)
            val b = 2
            assertTrue(sim.isChild(b))
            val m = sim.people.motherId[b]; val f = sim.people.fatherId[b]
            assertEquals(1, sim.people.sex[m].toInt()); assertEquals(0, sim.people.sex[f].toInt())
            assertEquals(sim.day, sim.people.birthDay[b])
            assertEquals(0, sim.people.age[b].toInt())
            assertTrue(sim.bookLine(b).contains("батьки"))
        }
    }

    @Test fun populationGrowsThenStopsAtHousingOrFood() {
        val sim = SimFactory.start(2)
        var peak = 0
        for (d in 1..400) {
            run(sim, 1)
            if (sim.gameOver) break
            peak = maxOf(peak, sim.aliveCount())
            // never more people and unborn children than beds (a founder hut may be the only bed place until the next stands)
            assertTrue("day $d: ${sim.housingUsed()} in ${sim.housingCapacity()} beds", sim.housingUsed() <= maxOf(sim.housingCapacity(), 2))
        }
        assertFalse("everybody died", sim.gameOver)
        assertTrue("peak $peak", peak >= 6)
        assertTrue(sim.aliveCount() <= sim.fam.maxPeople)
        for (p in 0 until sim.realCount) if (sim.people.motherId[p] >= 0) assertTrue(sim.people.motherId[p] < p)
    }

    @Test fun childrenDoNotWorkAndGrowUp() {
        val sim = SimFactory.start(1)
        run(sim, 60) { it.realCount > 2 }
        assertTrue(sim.realCount > 2)
        val b = 2
        run(sim, 8)
        assertTrue(sim.isChild(b))
        assertEquals(0, sim.people.carryAmt[b].toInt())
        assertTrue(sim.people.state[b].toInt() != S_WORK_NODE && sim.people.state[b].toInt() != S_BUILD)
        run(sim, 20) { !sim.isChild(b) }
        assertFalse(sim.isChild(b))
        assertTrue(sim.people.age[b] >= sim.fam.adultAge)
    }

    @Test fun familySurvivesSaveAndOldSavesLoad() {
        val sim = SimFactory.start(3)
        run(sim, 60) { it.pregnantCount() > 0 && it.realCount > 2 }
        val bytes = RunSnapshot.take(sim, null).encode()
        val back = RunSnapshot.restore(bytes, TestData.world, SimFactory.people, SimFactory.buildings).sim
        assertEquals(sim.realCount, back.realCount)
        assertEquals(sim.stateHash(), back.stateHash())
        run(sim, 10); run(back, 10)
        assertEquals(sim.stateHash(), back.stateHash())
        // a save from before Stage 4 has no family section: birth days come from the ages
        val parsed = SaveContainer.read(bytes)
        val old = SaveContainer.write(parsed.seed, parsed.worldSeconds,
            parsed.sections.values.filter { it.id != SEC_FAMILY }.map { Section(it.id, it.version, it.data) })
        val legacy = RunSnapshot.restore(old, TestData.world, SimFactory.people, SimFactory.buildings).sim
        for (p in 0 until legacy.realCount) assertEquals(legacy.people.age[p].toInt(), legacy.ageYears(p))
    }

    @Test fun oldPeopleDie() {
        val sim = SimFactory.start(1)
        sim.familyOn = true
        sim.people.age[0] = 70; sim.setBirthFromAge(0)
        run(sim, 120) { !it.isAlive(0) }
        assertFalse(sim.isAlive(0))
        assertTrue(sim.people.deathDay[0] > 0)
    }

    @Test fun familyCanBeSwitchedOff() {
        val sim = SimFactory.start(2)
        sim.familyOn = false
        run(sim, 60)
        assertEquals(2, sim.realCount)
    }
}
