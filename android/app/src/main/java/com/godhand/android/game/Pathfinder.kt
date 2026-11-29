package com.godhand.android.game

/** Stage 11 can swap the implementation (flow fields, hierarchical search) behind this interface. */
interface PathService {
    /**
     * Find a path from tile (sx, sy) to a goal rectangle (gx, gy, gw, gh): standing on it, or, if [adjacent],
     * standing next to it (8 neighbours, rectangle itself excluded). Writes tile indices (start excluded,
     * goal included) into [out] from [outOff], at most [cap]. Returns the length, or -1 if there is no path.
     */
    fun find(sx: Int, sy: Int, gx: Int, gy: Int, gw: Int, gh: Int, adjacent: Boolean, out: IntArray, outOff: Int, cap: Int): Int
}

/**
 * A* on the nav layer: 8 neighbours, no corner cutting, costs 10 / 14, binary heap, visited stamps so nothing is
 * cleared per query, and a node budget per query.
 */
class Pathfinder(private val map: GameMap, private val budget: Int = 20000) : PathService {
    private val w = map.width
    private val gScore = IntArray(map.size)
    private val parent = IntArray(map.size)
    private val stamp = IntArray(map.size)
    private var cur = 0
    private val heap = LongArray(budget * 8 + 16)
    private var heapN = 0

    var lastExpanded = 0; private set

    private fun push(f: Int, node: Int) {
        var i = heapN++
        val v = (f.toLong() shl 32) or node.toLong()
        while (i > 0) {
            val p = (i - 1) ushr 1
            if (heap[p] <= v) break
            heap[i] = heap[p]; i = p
        }
        heap[i] = v
    }

    private fun pop(): Long {
        val top = heap[0]
        val last = heap[--heapN]
        var i = 0
        while (true) {
            var c = 2 * i + 1
            if (c >= heapN) break
            if (c + 1 < heapN && heap[c + 1] < heap[c]) c++
            if (heap[c] >= last) break
            heap[i] = heap[c]; i = c
        }
        if (heapN > 0) heap[i] = last
        return top
    }

    private fun isGoal(x: Int, y: Int, gx: Int, gy: Int, gw: Int, gh: Int, adjacent: Boolean): Boolean {
        val inX = x >= gx && x < gx + gw
        val inY = y >= gy && y < gy + gh
        if (!adjacent) return inX && inY
        if (inX && inY) return false
        return x >= gx - 1 && x <= gx + gw && y >= gy - 1 && y <= gy + gh
    }

    private fun heuristic(x: Int, y: Int, gx: Int, gy: Int, gw: Int, gh: Int, adjacent: Boolean): Int {
        var dx = maxOf(gx - x, 0, x - (gx + gw - 1))
        var dy = maxOf(gy - y, 0, y - (gy + gh - 1))
        if (adjacent) { dx = maxOf(dx - 1, 0); dy = maxOf(dy - 1, 0) }
        val mn = minOf(dx, dy); val mx = maxOf(dx, dy)
        return 14 * mn + 10 * (mx - mn)
    }

    override fun find(sx: Int, sy: Int, gx: Int, gy: Int, gw: Int, gh: Int, adjacent: Boolean, out: IntArray, outOff: Int, cap: Int): Int {
        lastExpanded = 0
        if (!map.inside(sx, sy)) return -1
        cur++
        heapN = 0
        val start = sy * w + sx
        stamp[start] = cur; gScore[start] = 0; parent[start] = -1
        if (isGoal(sx, sy, gx, gy, gw, gh, adjacent)) return 0
        push(heuristic(sx, sy, gx, gy, gw, gh, adjacent), start)
        var expanded = 0
        while (heapN > 0 && expanded < budget) {
            val e = pop()
            val node = (e and 0xffffffffL).toInt()
            val f = (e ushr 32).toInt()
            val x = node % w; val y = node / w
            val g = gScore[node]
            if (f > g + heuristic(x, y, gx, gy, gw, gh, adjacent)) continue // stale duplicate
            expanded++
            if (isGoal(x, y, gx, gy, gw, gh, adjacent)) {
                lastExpanded = expanded
                return build(node, out, outOff, cap)
            }
            for (d in 0 until 8) {
                val dx = DX[d]; val dy = DY[d]
                val nx = x + dx; val ny = y + dy
                if (nx < 0 || ny < 0 || nx >= w || ny >= map.height) continue
                val ni = ny * w + nx
                if (map.nav[ni].toInt() == 0) continue
                if (dx != 0 && dy != 0 && (map.nav[y * w + nx].toInt() == 0 || map.nav[ny * w + x].toInt() == 0)) continue
                val ng = g + if (dx != 0 && dy != 0) 14 else 10
                if (stamp[ni] == cur && ng >= gScore[ni]) continue
                stamp[ni] = cur; gScore[ni] = ng; parent[ni] = node
                if (heapN < heap.size) push(ng + heuristic(nx, ny, gx, gy, gw, gh, adjacent), ni)
            }
        }
        lastExpanded = expanded
        return -1
    }

    private fun build(goal: Int, out: IntArray, outOff: Int, cap: Int): Int {
        var n = 0
        var t = goal
        while (parent[t] != -1) { n++; t = parent[t] }
        if (n > cap) return -1
        t = goal
        var k = n
        while (parent[t] != -1) { out[outOff + --k] = t; t = parent[t] }
        return n
    }

    companion object {
        private val DX = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1)
        private val DY = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)
    }
}
