package com.godhand.android.content

import org.json.JSONObject

class BuildingDef(
    val id: String, val w: Int, val h: Int, val wood: Int, val stone: Int, val work: Double,
    val blocks: Boolean, val housingSlots: Int, val storage: Int,
    /** People bring gathered goods here when it is the nearest drop-off (the wreck and sheds are drop-offs too). */
    val dropOff: Boolean = false,
    /** A post: gathering [boostResource] ("wood" or "stone") within [boostRadius] tiles of it is [boostSpeed] times faster. Empty = no boost. */
    val boostResource: String = "", val boostRadius: Int = 0, val boostSpeed: Double = 1.0,
)

/** One condition of a planner rule. [type] is one of [PlannerRule.TYPES]; [building] and [percent] are used by some types. */
class Condition(val type: String, val building: String, val percent: Int, val count: Int = 0)

/** A planner rule (Stage 5): when all [when] conditions hold, the settlement wants [build]. Higher [priority] goes first. [limit] caps the number of such buildings. */
class PlannerRule(val id: String, val build: String, val priority: Int, val limit: Int, val reason: String, val when_: List<Condition>) {
    companion object {
        /** none: no such building or site yet; done: at least one is finished; housing_short: the next child would not fit; stock_full: wood or stone fills percent of the storage; population_at_least: this many people alive. */
        val TYPES = listOf("none", "done", "housing_short", "stock_full", "population_at_least")
    }
}

/** buildings.json: types (size, cost, work time, housing, storage) and the planner rules that decide what to build. */
class BuildingsConfig(val types: List<BuildingDef>, val planner: List<PlannerRule>) {
    fun index(id: String) = types.indexOfFirst { it.id == id }
    fun def(id: String) = types[index(id)]

    companion object {
        const val FILE = "buildings.json"
        val REQUIRED = listOf("wreck", "campfire", "hut", "shed", "woodpost", "stonepost")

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
                    if (o.has("storage")) v.int(o, "storage") else 0,
                    o.has("dropOff") && v.bool(o, "dropOff"),
                    if (o.has("boost")) v.str(v.obj(o, "boost"), "resource") else "",
                    if (o.has("boost")) v.int(v.obj(o, "boost"), "radius") else 0,
                    if (o.has("boost")) v.num(v.obj(o, "boost"), "speed") else 1.0,
                ).also { d ->
                    if (d.boostResource != "" && d.boostResource != "wood" && d.boostResource != "stone") v.fail("boost resource must be wood or stone")
                    if (d.boostResource != "" && (d.boostRadius !in 1..60 || d.boostSpeed < 1.0 || d.boostSpeed > 5.0)) v.fail("bad boost radius or speed")
                }
            }
            if (types.map { it.id } != REQUIRED) v.fail("types must be exactly $REQUIRED in this order")
            val ids = types.map { it.id }
            val pa = v.arr(root, "planner")
            val rules = (0 until pa.length()).map { i ->
                val o = v.objAt(pa, i)
                val build = v.str(o, "build")
                if (build == "wreck" || build !in ids) v.fail("planner rule $i builds unknown '$build'")
                val wa = v.arr(o, "when")
                val conds = (0 until wa.length()).map { k ->
                    val c = v.objAt(wa, k)
                    val t = v.str(c, "type")
                    if (t !in PlannerRule.TYPES) v.fail("planner rule $i: unknown condition '$t'")
                    val b = if (c.has("building")) v.str(c, "building") else ""
                    if ((t == "none" || t == "done") && b !in ids) v.fail("planner rule $i: condition '$t' needs a known building")
                    val pc = if (c.has("percent")) v.int(c, "percent") else 0
                    if (t == "stock_full" && pc !in 1..100) v.fail("planner rule $i: percent must be 1..100")
                    val cnt = if (c.has("count")) v.int(c, "count") else 0
                    if (t == "population_at_least" && cnt !in 1..1000) v.fail("planner rule $i: count must be 1..1000")
                    Condition(t, b, pc, cnt)
                }
                PlannerRule(v.str(o, "id"), build, v.int(o, "priority"), if (o.has("limit")) v.int(o, "limit") else 1000, v.str(o, "reason"), conds)
            }
            if (rules.map { it.id }.toSet().size != rules.size) v.fail("duplicate planner rule id")
            if (rules.any { it.reason.isBlank() }) v.fail("every planner rule needs a reason")
            return BuildingsConfig(types, rules.sortedByDescending { it.priority })
        }
    }
}
