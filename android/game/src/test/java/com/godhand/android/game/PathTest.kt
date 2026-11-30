package com.godhand.android.game

import com.godhand.android.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A3: A* on crafted maps. */
class PathTest {
    private val cfg = TestData.world

    /** Map of '.' walkable, '#' blocked, top-left aligned in a 800x800 map of grass-only ground. */
    private fun craft(rows: List<String>): GameMap {
        val m = GameMap(cfg, 1)
        val grass = cfg.groundIndex("grass").toByte()
        val mountain = cfg.groundIndex("mountain").toByte()
        for (i in 0 until m.size) m.ground[i] = mountain
        for (y in rows.indices) for (x in rows[y].indices) m.ground[m.idx(x, y)] = if (rows[y][x] == '#') mountain else grass
        m.recomputeAllNav()
        return m
    }

    private fun run(m: GameMap, sx: Int, sy: Int, gx: Int, gy: Int, gw: Int = 1, gh: Int = 1, adj: Boolean = false): IntArray? {
        val out = IntArray(PATH_CAP)
        val n = Pathfinder(m).find(sx, sy, gx, gy, gw, gh, adj, out, 0, PATH_CAP)
        return if (n < 0) null else out.copyOf(n)
    }

    @Test fun straightLine() {
        val m = craft(listOf(".........."))
        val p = run(m, 0, 0, 9, 0)!!
        assertEquals(9, p.size)
        assertEquals(9, p.last())
    }

    @Test fun shortestAroundWall() {
        val m = craft(listOf(
            "..#..",
            "..#..",
            "..#..",
            ".....",
        ))
        val p = run(m, 0, 0, 4, 0)!!
        // down 3 (30) + right with diagonals: cost check via length: must go through row 3
        assertTrue(p.any { it / m.width == 3 })
        assertEquals(4, p.last())
        for (t in p) assertEquals(1, m.nav[t].toInt())
    }

    @Test fun neverCutsCorners() {
        val m = craft(listOf(
            ".#",
            "#.",
        ))
        // (0,0) -> (1,1) is a diagonal squeezed between two blocked tiles: forbidden
        assertEquals(null, run(m, 0, 0, 1, 1))
    }

    @Test fun diagonalAllowedWhenOpen() {
        val m = craft(listOf("..", ".."))
        assertEquals(1, run(m, 0, 0, 1, 1)!!.size)
    }

    @Test fun enclosedGivesNoPathWithinBudget() {
        val m = craft(listOf(
            ".#...",
            "##...",
            ".....",
        ))
        val t = System.nanoTime()
        assertEquals(null, run(m, 0, 0, 4, 2))
        assertTrue((System.nanoTime() - t) / 1e6 < 500)
    }

    @Test fun adjacentGoalToBlockedNode() {
        val m = craft(listOf(
            ".....",
            "..#..",
            ".....",
        ))
        // the "tree" at (2,1): any neighbour is fine, the node itself is never entered
        val p = run(m, 0, 0, 2, 1, adj = true)!!
        val last = p.last()
        val lx = last % m.width; val ly = last / m.width
        assertTrue(maxOf(Math.abs(lx - 2), Math.abs(ly - 1)) == 1)
        assertTrue(p.none { it == m.idx(2, 1) })
    }

    @Test fun adjacentToRectangle() {
        val m = craft(listOf("..........", "..........", "..........", ".........."))
        val p = run(m, 0, 0, 5, 1, 3, 2, adj = true)!!
        val last = p.last(); val lx = last % m.width; val ly = last / m.width
        val inside = lx in 5..7 && ly in 1..2
        assertTrue(!inside)
        assertTrue(lx in 4..8 && ly in 0..3)
    }

    @Test fun startAlreadyAtGoal() {
        val m = craft(listOf("...."))
        assertEquals(0, run(m, 1, 0, 1, 0)!!.size)
    }
}
