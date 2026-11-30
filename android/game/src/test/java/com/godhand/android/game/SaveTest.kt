package com.godhand.android.game

import com.godhand.android.TestData
import com.godhand.android.content.CalendarConfig
import com.godhand.android.content.WorldConfig
import com.godhand.android.game.save.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SaveTest {
    private val dt = 1f / 30f

    private fun save(sim: GameSim, view: ViewState? = null): ByteArray = RunSnapshot.take(sim, view).encode()
    private fun load(bytes: ByteArray): RestoredRun = RunSnapshot.restore(bytes, TestData.world, SimFactory.people, SimFactory.buildings)

    private fun refuse(bytes: ByteArray): SaveError {
        try { load(bytes) } catch (e: SaveException) { return e.kind }
        fail("the save was accepted"); throw IllegalStateException()
    }

    /** Stage 2 check: save, load, run 1000 steps equals run 1000 steps (state hash), at several moments of a run. */
    @Test fun saveLoadRunEqualsRun() {
        for ((seed, steps) in listOf(21L to 40, 22L to 900, 23L to 2500, 24L to 5000)) {
            val a = SimFactory.start(seed)
            repeat(steps) { a.step(dt) }
            val b = load(save(a)).sim
            assertEquals("seed $seed right after loading", a.stateHash(), b.stateHash())
            repeat(1000) { a.step(dt); b.step(dt) }
            assertEquals("seed $seed after 1000 more steps", a.stateHash(), b.stateHash())
            assertEquals(a.worldSeconds, b.worldSeconds, 0.0)
            assertEquals(a.time, b.time, 0f)
            for (k in 1..2) assertEquals(a.stock[k], b.stock[k])
            assertEquals(a.buildings.count, b.buildings.count)
        }
    }

    @Test fun savedMapKeepsMeteorCratersAndCutTrees() {
        val a = SimFactory.start(31)
        repeat(300) { a.step(dt) }
        val cx = a.map.landingX + 12; val cy = a.map.landingY
        a.destroyArea(cx, cy, 8)
        val b = load(save(a)).sim
        assertEquals(a.map.hash(), b.map.hash())
        assertEquals(a.map.landingX, b.map.landingX)
        for (o in 1..2) assertTrue(a.map.chunkNodes[o].contentEquals(b.map.chunkNodes[o]))
        assertTrue(a.map.nav.contentEquals(b.map.nav))
    }

    @Test fun skillLevelsFollowExperienceOnLoad() {
        val a = SimFactory.start(32)
        a.addXp(0, SK_WOOD, 5000)
        val b = load(save(a)).sim
        for (k in 0 until 3) {
            assertEquals(a.people.skillXp(0, k), b.people.skillXp(0, k))
            assertEquals(a.people.skill(0, k), b.people.skill(0, k))
            assertEquals(b.curve.levelOf(b.people.skillXp(0, k)), b.people.skill(0, k))
        }
    }

    @Test fun cameraIsKept() {
        val a = SimFactory.start(33)
        val r = load(save(a, ViewState(123.5f, 456.25f, 2.5f)))
        assertEquals(123.5f, r.view!!.camX, 0f); assertEquals(456.25f, r.view!!.camY, 0f); assertEquals(2.5f, r.view!!.zoom, 0f)
        assertEquals(null, load(save(a)).view)
    }

    @Test fun savedWorldClockAndDayArePreserved() {
        val a = SimFactory.start(34)
        repeat(30 * 200) { a.step(dt) }
        val b = load(save(a)).sim
        assertEquals(a.day, b.day)
        assertTrue(a.day > 3)
        assertEquals(a.calendar.label(a.worldSeconds), b.calendar.label(b.worldSeconds))
    }

    @Test fun savedMapIsSmall() {
        val a = SimFactory.start(35)
        repeat(300) { a.step(dt) }
        val bytes = save(a)
        assertTrue("save is ${bytes.size} bytes", bytes.size < 1_500_000)
    }

    @Test fun damagedFilesAreRefusedWithoutCrashing() {
        val a = SimFactory.start(41)
        repeat(300) { a.step(dt) }
        val good = save(a)
        // empty, garbage, truncated at many places
        assertEquals(SaveError.CORRUPT, refuse(ByteArray(0)))
        assertEquals(SaveError.CORRUPT, refuse(ByteArray(500) { it.toByte() }))
        for (cut in listOf(3, 10, 30, 80, good.size / 2, good.size - 1)) assertEquals("cut $cut", SaveError.CORRUPT, refuse(good.copyOf(cut)))
        assertEquals(SaveError.CORRUPT, refuse(good + byteArrayOf(1)))
        // one flipped byte anywhere is caught by a checksum
        val step = maxOf(1, good.size / 97)
        var at = 0
        while (at < good.size) {
            val bad = good.copyOf(); bad[at] = (bad[at].toInt() xor 0x5A).toByte()
            val kind = refuse(bad)
            assertTrue("byte $at gave $kind", kind == SaveError.CORRUPT || (at in 4..5 && kind == SaveError.TOO_NEW))
            at += step
        }
    }

    @Test fun newerFormatIsRefusedAsTooNew() {
        val a = SimFactory.start(42)
        val good = save(a)
        val bad = good.copyOf(); bad[5] = (FORMAT_VERSION + 1).toByte() // low byte of the format number
        assertEquals(SaveError.TOO_NEW, refuse(bad))
    }

    @Test fun newerSectionIsRefusedAsTooNew() {
        val a = SimFactory.start(43)
        val p = SaveContainer.read(save(a))
        val sections = p.sections.values.map { if (it.id == SEC_PEOPLE) Section(it.id, 99, it.data) else it }
        assertEquals(SaveError.TOO_NEW, refuse(SaveContainer.write(p.seed, p.worldSeconds, sections)))
    }

    @Test fun missingOrUnknownSections() {
        val a = SimFactory.start(44)
        repeat(100) { a.step(dt) }
        val p = SaveContainer.read(save(a))
        val withoutPeople = p.sections.values.filter { it.id != SEC_PEOPLE }
        assertEquals(SaveError.CORRUPT, refuse(SaveContainer.write(p.seed, p.worldSeconds, withoutPeople)))
        // a section from a later stage that this build does not know is skipped
        val extra = p.sections.values + Section(77, 1, byteArrayOf(1, 2, 3))
        val b = load(SaveContainer.write(p.seed, p.worldSeconds, extra)).sim
        assertEquals(a.stateHash(), b.stateHash())
    }

    @Test fun contentChangesAreSurvivedOrRefusedClearly() {
        val a = SimFactory.start(45)
        // a building type that no longer exists in buildings.json is a clear INCOMPATIBLE refusal, not a crash
        val p = SaveContainer.read(save(a))
        val bad = p.sections.values.map {
            if (it.id != SEC_BUILDINGS) it else {
                val s = String(it.data, Charsets.ISO_8859_1).replace("wreck", "wrack")
                Section(it.id, it.version, s.toByteArray(Charsets.ISO_8859_1))
            }
        }
        assertEquals(SaveError.INCOMPATIBLE, refuse(SaveContainer.write(p.seed, p.worldSeconds, bad)))
    }

    @Test fun storeWritesAtomicallyAndKeepsTheNewestSnapshot() {
        val dir = java.io.File(System.getProperty("java.io.tmpdir"), "ghsave" + System.nanoTime()).also { it.mkdirs() }
        try {
            val store = SaveStore(dir)
            assertFalse(store.exists())
            val a = SimFactory.start(46)
            val s1 = RunSnapshot.take(a, null)
            repeat(60) { a.step(dt) }
            val s2 = RunSnapshot.take(a, null)
            assertTrue(store.write(s2.seq, s2.encode()))
            assertFalse("an older snapshot must not replace a newer one", store.write(s1.seq, s1.encode()))
            assertEquals(a.stateHash(), load(store.read()!!).sim.stateHash())
            assertFalse(java.io.File(dir, "run.ghs.tmp").exists())
            // an update marker leads to a resume only when the versions really changed
            store.markResume(5, 7)
            assertFalse(store.takeResume(5, 7))
            store.markResume(5, 7)
            assertTrue(store.takeResume(5, 8))
            assertFalse(store.takeResume(5, 8))
            store.delete()
            assertFalse(store.exists())
        } finally { dir.deleteRecursively() }
    }
}

class CalendarTest {
    private val cfg = CalendarConfig.DEFAULT
    private val cal = WorldCalendar(cfg)

    @Test fun daysHoursAndYears() {
        assertEquals(1, cal.day(0.0))
        assertEquals(8.0, cal.hour(0.0), 1e-9)          // a run starts in the morning
        assertEquals(1, cal.day(15.9 * cfg.dayLength / 24 * 24 / 24)) // still the first day well before midnight
        val toMidnight = (24.0 - cfg.startHour) / 24.0 * cfg.dayLength
        assertEquals(1, cal.day(toMidnight - 0.01)); assertEquals(2, cal.day(toMidnight + 0.01))
        assertEquals(0.0, cal.hour(toMidnight), 1e-6)
        assertEquals(1, cal.year(28)); assertEquals(2, cal.year(29))
        assertEquals(0, cal.season(1)); assertEquals(0, cal.season(7)); assertEquals(1, cal.season(8)); assertEquals(3, cal.season(28)); assertEquals(0, cal.season(29))
        assertEquals("День 1 · 08:00", cal.label(0.0))
        assertTrue(cal.label(29 * cfg.dayLength).contains("рік 2"))
    }

    @Test fun nextMorningIsAhead() {
        for (t in listOf(0.0, 10.0, 59.0, 123.4, 1000.0)) {
            val m = cal.nextTimeOfDay(t, 6.0)
            assertTrue(m > t && m - t <= cfg.dayLength + 1e-9)
            assertEquals(6.0, cal.hour(m), 1e-6)
        }
    }

    @Test fun lightIsBrightAtNoonDarkAtNightAndSmoothBetween() {
        assertEquals(0xFFFFFFFF.toInt(), DayLight.tint(cfg, 12.0))
        assertEquals(0xFF4B5A8F.toInt(), DayLight.tint(cfg, 2.0))
        assertEquals(DayLight.tint(cfg, 23.99) and 0xFFFFFF, DayLight.tint(cfg, 0.0) and 0xFFFFFF) // wraps over midnight
        assertEquals(0f, DayLight.glow(DayLight.tint(cfg, 12.0)), 0f)
        assertEquals(1f, DayLight.glow(DayLight.tint(cfg, 2.0)), 0f)
        var prev = DayLight.tint(cfg, 0.0)
        var h = 0.05
        while (h < 24.0) { // no jumps: neighbouring samples differ by a few colour steps at most
            val c = DayLight.tint(cfg, h)
            for (s in intArrayOf(0, 8, 16)) assertTrue("jump at $h", Math.abs(((c shr s) and 255) - ((prev shr s) and 255)) < 12)
            prev = c; h += 0.05
        }
    }

    @Test fun calendarConfigIsValidatedAndOptional() {
        val base = TestData.text("world.json")
        assertEquals(60.0, WorldConfig.parse(base).calendar.dayLength, 0.0)
        val noCalendar = org.json.JSONObject(base).also { it.remove("calendar") }.toString()
        assertEquals(CalendarConfig.DEFAULT.dayLength, WorldConfig.parse(noCalendar).calendar.dayLength, 0.0)
        fun bad(change: (org.json.JSONObject) -> Unit) {
            val o = org.json.JSONObject(base); change(o.getJSONObject("calendar"))
            try { WorldConfig.parse(o.toString()); fail("accepted") } catch (e: com.godhand.android.content.ConfigException) { }
        }
        bad { it.put("dayLength", 1) }
        bad { it.put("daysPerYear", 30) }
        bad { it.put("startHour", 24) }
        bad { it.put("autosaveDays", 0) }
        bad { it.remove("light") }
        bad { it.getJSONArray("light").getJSONObject(1).put("hour", 0) }
        bad { it.getJSONArray("light").getJSONObject(1).put("color", "red") }
    }
}
