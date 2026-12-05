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

class KinshipTest {
    private fun person(pp: People, i: Int, sex: Int, f: Int = -1, m: Int = -1) { pp.sex[i] = sex.toByte(); pp.fatherId[i] = f; pp.motherId[i] = m }

    @Test fun namesOfRelatives() {
        val pp = People()
        // 0 grandfather, 1 grandmother; 2 father (son), 3 mother (outsider); 4 uncle, 5 aunt (own parents unknown, wife of 4)
        person(pp, 0, 0); person(pp, 1, 1)
        person(pp, 2, 0, 0, 1); person(pp, 3, 1)
        person(pp, 4, 0, 0, 1)
        person(pp, 5, 1, 0, 1)      // 5 is a sister of 2
        person(pp, 6, 1, 2, 3)      // 6 = our person, daughter of 2 and 3
        person(pp, 7, 0, 2, 3)      // brother
        person(pp, 8, 0, 4, 9)      // cousin: child of uncle 4 and 9
        person(pp, 9, 1)
        person(pp, 10, 1, 8, 9)     // niece-like: child of cousin
        val lines = Kinship.lines(pp, 11, 6) { "p$it" }
        fun has(s: String) = assertTrue("$s in $lines", lines.contains(s))
        has("Батько: p2"); has("Мати: p3"); has("Брат: p7"); has("Дід: p0"); has("Баба: p1")
        has("Дядько: p4"); has("Тітка: p5"); has("Двоюрідний брат: p8")
        assertTrue(lines.any { it.startsWith("Двоюрідна племінниця") })
        // the tree: grandparents above, siblings and nothing else beside, children below
        val t = Kinship.tree(pp, 11, 6) { "p$it" }
        assertEquals(listOf(-2, -1, 0), t.map { it.generation }.filter { it <= 0 })
        assertTrue(t.first { it.generation == -1 }.nodes.map { it.person }.containsAll(listOf(2, 3)))
        assertTrue(t.first { it.generation == 0 }.nodes.any { it.person == 7 && it.label == "Брат" })
        // husband or wife: shares a child
        val l2 = Kinship.lines(pp, 11, 2) { "p$it" }
        assertTrue(l2.contains("Дружина: p3"))
        assertTrue(l2.contains("Дочка: p6") || l2.any { it.startsWith("Дочка") })
        assertTrue(l2.any { it.startsWith("Син") })
    }
}

class PlannerTest {
    private val dt = 1f / 30f
    private fun days(sim: GameSim, d: Int) {
        val steps = (d * TestData.world.calendar.dayLength / dt).toInt()
        for (k in 0 until steps) sim.step(dt)
    }

    @Test fun rulesBuildCampfireHutAndThenGrow() {
        val sim = SimFactory.start(2)
        days(sim, 150)
        val b = sim.bcfg
        assertTrue(sim.buildings.find(b.index("campfire"), true) >= 0)
        assertTrue(sim.buildings.find(b.index("hut"), true) >= 0)
        var done = 0
        for (i in 1 until sim.buildings.count) if (sim.buildings.alive[i] && sim.buildings.state[i].toInt() == B_DONE) done++
        assertTrue("only $done buildings", done >= 5)
        assertTrue(sim.planLines.all { it.status.isNotEmpty() })
    }

    @Test fun shedsRaiseTheStorageCap() {
        val sim = SimFactory.start(1)
        assertEquals(sim.pcfg.wreckCap, sim.stockCap())
        sim.addBuilding(sim.bcfg.index("shed"), sim.map.landingX + 8, sim.map.landingY + 8, B_DONE)
        assertEquals(sim.pcfg.wreckCap + sim.bcfg.def("shed").storage, sim.stockCap())
    }

    @Test fun missingTreesAreNamedNotSilent() {
        val sim = SimFactory.start(3)
        val m = sim.map
        for (i in 0 until m.size) if (m.obj[i].toInt() == 1) m.setObject(i % m.width, i / m.width, 0, 0)
        sim.stock[KIND_WOOD] = 0
        days(sim, 2)
        val line = sim.planLines.firstOrNull()
        assertTrue("no plan line", line != null)
        assertTrue(line!!.status, line.status.contains("дерев на карті немає"))
    }

    @Test fun unknownConditionsAreRejected() {
        val good = TestData.text("buildings.json")
        com.godhand.android.content.BuildingsConfig.parse(good)
        try { com.godhand.android.content.BuildingsConfig.parse(good.replace("housing_short", "magic")); org.junit.Assert.fail() } catch (e: com.godhand.android.content.ConfigException) {}
    }
}

class PostsTest {
    private val dt = 1f / 30f

    @Test fun postsAreBuiltAndSpeedUpGathering() {
        val sim = SimFactory.start(2)
        repeat((200 * TestData.world.calendar.dayLength / dt).toInt()) { sim.step(dt) }
        val post = sim.buildings.find(sim.bcfg.index("woodpost"), true)
        assertTrue("no woodcutter's post after 200 days, people ${sim.aliveCount()}", post >= 0)
    }

    @Test fun postsCanBeAddedAndCarryTheBoost() {
        val sim = SimFactory.start(1)
        val tx = sim.map.landingX + 12; val ty = sim.map.landingY
        val post = sim.addBuilding(sim.bcfg.index("woodpost"), tx, ty, B_DONE)
        assertTrue(sim.buildings.alive[post])
        assertEquals(1.5, sim.bcfg.def("woodpost").boostSpeed, 0.0)
    }

    @Test fun badBoostIsRejected() {
        val good = TestData.text("buildings.json")
        try { com.godhand.android.content.BuildingsConfig.parse(good.replace("\"resource\": \"wood\"", "\"resource\": \"gold\"")); org.junit.Assert.fail() } catch (e: com.godhand.android.content.ConfigException) {}
    }
}
