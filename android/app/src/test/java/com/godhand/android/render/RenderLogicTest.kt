package com.godhand.android.render

import com.godhand.android.TestData
import com.godhand.android.content.ArtConfig
import com.godhand.android.content.ConfigException
import com.godhand.android.content.WorldConfig
import com.godhand.android.game.GroundBake
import com.godhand.android.game.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RenderLogicTest {
    @Test fun lruNeverExceedsCapacity() {
        val lru = SlotLru(24)
        val rnd = java.util.Random(1)
        val slots = HashSet<Int>()
        for (i in 0 until 5000) {
            val key = rnd.nextInt(64)
            var s = lru.find(key)
            if (s < 0) s = lru.take(key)
            slots.add(s)
            assertTrue(lru.used <= 24)
        }
        assertTrue(slots.all { it in 0 until 24 })
    }

    @Test fun lruEvictsOldestAndHonoursProtection() {
        val lru = SlotLru(2)
        lru.take(1); lru.take(2)
        lru.find(1)
        lru.take(3) // evicts 2
        assertTrue(lru.find(2) < 0)
        assertTrue(lru.find(1) >= 0 && lru.find(3) >= 0)
        assertEquals(-1, lru.take(4) { true }) // all protected
    }

    @Test fun p95() {
        val s = FrameStats(100)
        for (i in 1..100) s.add(i.toFloat())
        assertEquals(95f, s.p95(), 1f)
        assertEquals(50.5f, s.avg(), 0.01f)
    }

    @Test fun bakedChunkIsDeterministicAndFilled() {
        val w = TestData.world
        val art = ArtConfig.parse(TestData.text("art_world.json"), WorldConfig.REQUIRED_GROUND)
        val map = WorldGen.generate(w, 5)
        val b = GroundBake(map, art)
        val a1 = IntArray(GroundBake.CHUNK_PX * GroundBake.CHUNK_PX)
        val a2 = IntArray(a1.size)
        b.bakeChunk(3, 4, a1); b.bakeChunk(3, 4, a2)
        assertTrue(a1.contentEquals(a2))
        assertTrue(a1.all { (it ushr 24) == 0xFF })
        val a3 = IntArray(a1.size)
        b.bakeChunk(4, 4, a3)
        assertTrue(!a1.contentEquals(a3))
        assertEquals(512 * 512 * 2, GroundBake.chunkBytes565())
    }

    @Test fun artValidation() {
        val good = TestData.text("art_world.json")
        ArtConfig.parse(good, WorldConfig.REQUIRED_GROUND)
        fun bad(t: String) { try { ArtConfig.parse(t, WorldConfig.REQUIRED_GROUND); fail() } catch (_: ConfigException) {} }
        bad("{}")
        bad(good.replace("\"tile\":16", "\"tile\":8"))
        bad(good.replace("\"mountain\"", "\"hill\""))
        bad(good.replace("#1f4f8a", "blue"))
    }
}

class AtlasPackTest {
    @Test fun packsWithoutOverlapAndWithinWidth() {
        val w = intArrayOf(16, 16, 32, 48, 16, 32)
        val h = intArrayOf(32, 32, 32, 32, 16, 16)
        val r = AtlasPack.pack(w, h, 64)
        for (i in w.indices) {
            assertTrue(r.x[i] + w[i] <= 64 && r.y[i] + h[i] <= r.height)
            for (j in 0 until i) {
                val sep = r.x[i] + w[i] <= r.x[j] || r.x[j] + w[j] <= r.x[i] || r.y[i] + h[i] <= r.y[j] || r.y[j] + h[j] <= r.y[i]
                assertTrue("$i overlaps $j", sep)
            }
        }
    }
}
