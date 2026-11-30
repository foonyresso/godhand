package com.godhand.android.content

import org.json.JSONObject

class GroundDef(val id: String, val walkable: Boolean, val colors: IntArray)
class ObjectDef(val id: String, val blocks: Boolean, val resource: String, val amount: Int, val secondsPerUnit: Double)
class GenParams(
    val octaves: Int, val scale: Double, val waterLevel: Double, val deepShare: Double, val sandShare: Double,
    val mountainShare: Double, val falloff: Double, val forestDensity: Double, val boulderDensity: Double,
)
class LandingRules(val minBorderDistance: Int, val minTrees: Int, val minBoulders: Int, val radius: Int)

/** world.json: map size, ground and object types, generator parameters, landing rules. */
class WorldConfig(
    val mapW: Int, val mapH: Int,
    val ground: List<GroundDef>, val objects: List<ObjectDef>,
    val gen: GenParams, val landing: LandingRules,
    val calendar: CalendarConfig = CalendarConfig.DEFAULT,
) {
    /** The same content with another map size: a loaded save keeps the size its map was made with. */
    fun withMapSize(w: Int, h: Int) = WorldConfig(w, h, ground, objects, gen, landing, calendar)

    fun groundIndex(id: String): Int = ground.indexOfFirst { it.id == id }
    /** Object byte in the map layer: 1-based position in the list (0 = none). */
    fun objectIndex(id: String): Int = objects.indexOfFirst { it.id == id } + 1

    companion object {
        const val FILE = "world.json"
        val REQUIRED_GROUND = listOf("deep_water", "shallow_water", "sand", "grass", "scorched", "mountain")
        val REQUIRED_OBJECTS = listOf("tree", "boulder")

        fun parse(text: String): WorldConfig {
            val v = Jv(FILE)
            val root = try { JSONObject(text) } catch (e: Exception) { v.fail("not valid JSON") }
            val map = v.obj(root, "map")
            val w = v.int(map, "width")
            val h = v.int(map, "height")
            if (w < 32 || h < 32 || w % 32 != 0 || h % 32 != 0) v.fail("map size must be a multiple of 32")
            val ga = v.arr(root, "ground")
            val ground = (0 until ga.length()).map { i ->
                val o = v.objAt(ga, i)
                val ca = v.arr(o, "colors")
                if (ca.length() == 0) v.fail("ground needs colors")
                GroundDef(v.str(o, "id"), v.bool(o, "walkable"), IntArray(ca.length()) { v.color(v.strAt(ca, it)) })
            }
            if (ground.map { it.id }.toSet() != REQUIRED_GROUND.toSet() || ground.size != REQUIRED_GROUND.size)
                v.fail("ground ids must be exactly $REQUIRED_GROUND")
            val oa = v.arr(root, "objects")
            val objects = (0 until oa.length()).map { i ->
                val o = v.objAt(oa, i)
                ObjectDef(v.str(o, "id"), v.bool(o, "blocks"), v.str(o, "resource"), v.int(o, "amount"), v.num(o, "secondsPerUnit"))
            }
            if (objects.map { it.id } != REQUIRED_OBJECTS) v.fail("objects must be exactly $REQUIRED_OBJECTS in this order")
            if (objects.any { it.amount < 1 || it.amount > 255 || it.secondsPerUnit <= 0.0 }) v.fail("bad object numbers")
            val g = v.obj(root, "gen")
            val gen = GenParams(
                v.int(g, "octaves"), v.num(g, "scale"), v.num(g, "waterLevel"), v.num(g, "deepShare"),
                v.num(g, "sandShare"), v.num(g, "mountainShare"), v.num(g, "falloff"),
                v.num(g, "forestDensity"), v.num(g, "boulderDensity"),
            )
            if (gen.octaves !in 1..8 || gen.scale < 4.0) v.fail("bad octaves or scale")
            if (gen.waterLevel + gen.sandShare + gen.mountainShare >= 0.95) v.fail("shares are too big")
            if (gen.deepShare > 1.0 || gen.forestDensity > 0.9 || gen.boulderDensity > 0.5) v.fail("share out of range")
            val l = v.obj(root, "landing")
            val landing = LandingRules(v.int(l, "minBorderDistance"), v.int(l, "minTrees"), v.int(l, "minBoulders"), v.int(l, "radius"))
            if (landing.radius < 4 || landing.radius > 30) v.fail("bad landing radius")
            return WorldConfig(w, h, ground, objects, gen, landing, CalendarConfig.parse(root, v))
        }
    }
}
