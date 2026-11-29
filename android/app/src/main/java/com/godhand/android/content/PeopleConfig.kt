package com.godhand.android.content

import org.json.JSONObject

/** people.json: speed, carry, work and planner constants, name lists. */
class PeopleConfig(
    val speedTiles: Double, val carry: Int, val plannerInterval: Double, val pause: Double,
    val wanderRadius: Int, val wanderPauseMin: Double, val wanderPauseMax: Double,
    val searchRadius: Int, val reservationTimeout: Double, val blacklistSeconds: Double,
    val stockWood: Int, val stockStone: Int, val wreckCap: Int,
    val maleNames: List<String>, val femaleNames: List<String>,
) {
    companion object {
        const val FILE = "people.json"

        fun parse(text: String): PeopleConfig {
            val v = Jv(FILE)
            val root = try { JSONObject(text) } catch (e: Exception) { v.fail("not valid JSON") }
            val wander = v.obj(root, "wander")
            val stock = v.obj(root, "stockTargets")
            val names = v.obj(root, "names")
            fun list(key: String): List<String> {
                val a = v.arr(names, key)
                if (a.length() == 0) v.fail("names.$key is empty")
                return (0 until a.length()).map { v.strAt(a, it) }
            }
            val c = PeopleConfig(
                v.num(root, "speed"), v.int(root, "carry"), v.num(root, "plannerInterval"), v.num(root, "pause"),
                v.int(wander, "radius"), v.num(wander, "pauseMin"), v.num(wander, "pauseMax"),
                v.int(root, "searchRadius"), v.num(root, "reservationTimeout"), v.num(root, "blacklistSeconds"),
                v.int(stock, "wood"), v.int(stock, "stone"), v.int(root, "wreckCap"),
                list("male"), list("female"),
            )
            if (c.speedTiles <= 0.0 || c.speedTiles > 20.0) v.fail("bad speed")
            if (c.carry < 1 || c.carry > 100) v.fail("bad carry")
            if (c.plannerInterval < 0.05 || c.pause > 60.0) v.fail("bad timing")
            if (c.wanderPauseMax < c.wanderPauseMin) v.fail("wander pause range")
            if (c.searchRadius < 1 || c.searchRadius > 200 || c.wanderRadius < 1 || c.wanderRadius > 50) v.fail("bad radius")
            if (c.wreckCap < 1) v.fail("bad wreckCap")
            return c
        }
    }
}
