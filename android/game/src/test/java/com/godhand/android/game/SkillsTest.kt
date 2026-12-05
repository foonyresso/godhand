package com.godhand.android.game

import com.godhand.android.TestData
import com.godhand.android.content.ConfigException
import com.godhand.android.content.PeopleConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SkillsTest {
    private val cfg = SimFactory.people.skills

    @Test fun curveStartsAtLevelOneAndGrowsStrictly() {
        val c = SkillCurve(cfg)
        assertEquals(99, c.maxLevel)
        assertEquals(0, c.at(1))
        for (l in 1 until c.maxLevel) assertTrue("level $l", c.step(l) >= 1 && c.at(l + 1) > c.at(l))
        assertEquals(0, c.step(c.maxLevel))
        assertEquals(c.total, c.at(c.maxLevel))
        // later levels cost more than early ones
        assertTrue(c.step(98) > c.step(1))
    }

    @Test fun levelOfMatchesThresholds() {
        val c = SkillCurve(cfg)
        assertEquals(1, c.levelOf(0))
        for (l in 2..c.maxLevel) {
            assertEquals(l, c.levelOf(c.at(l)))
            assertEquals(l - 1, c.levelOf(c.at(l) - 1))
        }
        assertEquals(c.maxLevel, c.levelOf(Int.MAX_VALUE))
    }

    @Test fun addXpRaisesLevelAndStopsAtTheTop() {
        val sim = SimFactory.start(3)
        val c = sim.curve
        val before = sim.people.skill(0, SK_WOOD)
        sim.addXp(0, SK_WOOD, c.step(before) - (sim.people.skillXp(0, SK_WOOD) - c.at(before)))
        assertEquals(before + 1, sim.people.skill(0, SK_WOOD))
        assertEquals(1, sim.levelUps.size)
        val e = sim.levelUps[0]
        assertEquals(0, e shr 16); assertEquals(SK_WOOD, (e shr 8) and 0xFF); assertEquals(before + 1, e and 0xFF)
        // other people and skills stay untouched
        assertEquals(c.at(sim.people.skill(1, SK_STONE)), sim.people.skillXp(1, SK_STONE))
        sim.addXp(0, SK_WOOD, Int.MAX_VALUE / 2)
        sim.addXp(0, SK_WOOD, 1_000_000)
        assertEquals(c.maxLevel, sim.people.skill(0, SK_WOOD))
        assertEquals(c.total, sim.people.skillXp(0, SK_WOOD))
        sim.addXp(0, SK_WOOD, 0); sim.addXp(0, SK_WOOD, -5)
        assertEquals(c.total, sim.people.skillXp(0, SK_WOOD))
    }

    @Test fun workFactorIsSoft() {
        val sim = SimFactory.start(3)
        sim.people.skills[0 * SKILL_CAP + SK_WOOD] = 1
        assertEquals(1f, sim.workFactor(0, SK_WOOD), 1e-6f)
        sim.people.skills[0 * SKILL_CAP + SK_WOOD] = sim.curve.maxLevel.toShort()
        val top = sim.workFactor(0, SK_WOOD)
        assertTrue("top level factor $top", top > 1f && top <= 1.25f)
    }

    private fun total(sim: GameSim, k: Int): Long {
        var n = 0L
        for (p in 0 until sim.realCount) n += sim.people.skillXp(p, k)
        return n
    }

    /** Xp comes only from work: every gathered unit and every full second of building, nothing else. */
    @Test fun xpMatchesTheWorkDone() {
        for (seed in 1L..5L) {
            val sim = SimFactory.start(seed)
            val w0 = total(sim, SK_WOOD); val s0 = total(sim, SK_STONE); val b0 = total(sim, SK_BUILD)
            var t = 0f
            while (t < 400f && !sim.stage1Done) { sim.step(1f / 30f); t += 1f / 30f }
            assertTrue("seed $seed stage 1 not done", sim.stage1Done)
            val sk = sim.pcfg.skills.list
            assertEquals("seed $seed wood xp", sim.gathered[KIND_WOOD].toLong() * sk[SK_WOOD].xp, total(sim, SK_WOOD) - w0)
            assertEquals("seed $seed stone xp", sim.gathered[KIND_STONE].toLong() * sk[SK_STONE].xp, total(sim, SK_STONE) - s0)
            // campfire 8 s + hut 30 s of work, one xp step per full second
            val work = sim.bcfg.def("campfire").work + sim.bcfg.def("hut").work
            assertEquals("seed $seed build xp", work.toLong() * sk[SK_BUILD].xp, total(sim, SK_BUILD) - b0)
            for (p in 0 until sim.realCount) for (k in sk.indices) {
                assertEquals(sim.curve.levelOf(sim.people.skillXp(p, k)), sim.people.skill(p, k))
            }
        }
    }

    @Test fun skillsStaySeedDeterministic() {
        fun run(): Long { val s = SimFactory.start(21); repeat(3000) { s.step(1f / 30f) }; return s.stateHash() }
        assertEquals(run(), run())
    }

    // ---- people.json validation ----
    private fun withSkills(edit: (String) -> String): String = edit(TestData.text("people.json"))

    private fun rejected(text: String, part: String) {
        try { PeopleConfig.parse(text); fail("accepted a bad file ($part)") }
        catch (e: ConfigException) { assertTrue(e.message, e.message!!.contains(part)) }
    }

    @Test fun badSkillConfigIsRejected() {
        rejected(withSkills { it.replace("\"maxLevel\": 99", "\"maxLevel\": 1") }, "maxLevel")
        rejected(withSkills { it.replace("\"maxLevel\": 99", "\"maxLevel\": 300") }, "maxLevel")
        rejected(withSkills { it.replace("\"base\": 30", "\"base\": 0") }, "curve")
        rejected(withSkills { it.replace("\"speedPerLevel\": 0.002", "\"speedPerLevel\": 0.5") }, "speedPerLevel")
        rejected(withSkills { it.replace("\"id\": \"wood\"", "\"id\": \"fire\"") }, "skills must start with")
        rejected(withSkills { it.replace("\"xp\": 5", "\"xp\": 0") }, "xp")
        rejected(withSkills { Regex("\"skills\": \\{.*?\\n  \\},\\n", RegexOption.DOT_MATCHES_ALL).replace(it, "") }, "skills")
        // a power so steep the total would not fit in Int
        rejected(withSkills { it.replace("\"power\": 1.5", "\"power\": 4").replace("\"maxLevel\": 99", "\"maxLevel\": 255").replace("\"factor\": 3", "\"factor\": 500000") }, "too steep")
    }

    @Test fun anExtraSkillIsJustAnotherEntry() {
        val text = withSkills { it.replace("{\"id\": \"build\",", "{\"id\": \"farm\", \"name\": \"Землеробство\", \"xp\": 4},\n      {\"id\": \"build\",") }
        // inserted before build: the three required ids must come first
        rejected(text, "skills must start with")
        val ok = withSkills { it.replace("\"xp\": 2}\n", "\"xp\": 2},\n      {\"id\": \"farm\", \"name\": \"Землеробство\", \"xp\": 4}\n") }
        val c = PeopleConfig.parse(ok)
        assertEquals(4, c.skills.list.size)
        val sim = GameSim(SimFactory.start(1).map, TestData.world, c, SimFactory.buildings)
        sim.crashAt(10, 10)
        sim.addXp(0, 3, 100)
        assertTrue(sim.people.skillXp(0, 3) >= 100)
    }
}
