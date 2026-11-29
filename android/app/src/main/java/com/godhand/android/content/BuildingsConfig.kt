package com.godhand.android.content

import org.json.JSONObject

class BuildingDef(
    val id: String, val w: Int, val h: Int, val wood: Int, val stone: Int, val work: Double,
    val blocks: Boolean, val housingSlots: Int,
)

/** buildings.json: types, size, cost, work time and the throw-away start plan (Stage 5 replaces it). */
class BuildingsConfig(val types: List<BuildingDef>, val startPlan: List<String>) {
    fun index(id: String) = types.indexOfFirst { it.id == id }
    fun def(id: String) = types[index(id)]

    companion object {
        const val FILE = "buildings.json"
        val REQUIRED = listOf("wreck", "campfire", "hut")

        fun parse(text: String): BuildingsConfig {
            val v = Jv(FILE)
            val root = try { JSONObject(text) } catch (e: Exception) { v.fail("not valid JSON") }
            val ta = v.arr(root, "types")
            val types = (0 until ta.length()).map { i ->
                val o = v.objAt(ta, i)
                val size = v.arr(o, "size")
                if (size.length() != 2) v.fail("size needs 2 numbers")
                val w = size.opt(0) as? Int ?: v.fail("bad size")
                val h = size.opt(1) as? Int ?: v.fail("bad size")
                if (w !in 1..8 || h !in 1..8) v.fail("bad size")
                val cost = v.obj(o, "cost")
                for (k in cost.keys()) if (k != "wood" && k != "stone") v.fail("unknown resource '$k'")
                BuildingDef(
                    v.str(o, "id"), w, h,
                    if (cost.has("wood")) v.int(cost, "wood") else 0,
                    if (cost.has("stone")) v.int(cost, "stone") else 0,
                    v.num(o, "work"), v.bool(o, "blocks"),
                    if (o.has("housingSlots")) v.int(o, "housingSlots") else 0,
                )
            }
            if (types.map { it.id } != REQUIRED) v.fail("types must be exactly $REQUIRED in this order")
            val pa = v.arr(root, "startPlan")
            val plan = (0 until pa.length()).map { v.strAt(pa, it) }
            if (plan.any { it == "wreck" || it !in REQUIRED }) v.fail("unknown id in startPlan")
            return BuildingsConfig(types, plan)
        }
    }
}
