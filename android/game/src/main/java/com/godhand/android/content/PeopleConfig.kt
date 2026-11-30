package com.godhand.android.content

import org.json.JSONObject

/** One skill: [xp] is what one action gives (a gathered unit; for building, one full second of work). */
class SkillDef(val id: String, val name: String, val xp: Int)

/**
 * Skills and levels (GAME_DESIGN 4.4a). Level 1 .. [maxLevel]; level L to L+1 costs `round(base + factor * L^power)` xp.
 * [speedPerLevel]: soft work-speed bonus per level above 1 (0 = levels do not change speed).
 */
class SkillsConfig(
    val maxLevel: Int, val base: Double, val factor: Double, val power: Double, val speedPerLevel: Double,
    val list: List<SkillDef>,
) {
    /** Xp to go from [level] to the next one. */
    fun stepCost(level: Int): Long = Math.round(base + factor * Math.pow(level.toDouble(), power))

    companion object {
        /** The first skills, in this order: game code refers to them by index (SK_WOOD, SK_STONE, SK_BUILD). New skills go after them. */
        val REQUIRED = listOf("wood", "stone", "build")
        const val MAX_SKILLS = 16 // slots per person (SKILL_CAP in game/Skills.kt)
    }
}

/** people.json: speed, carry, work and planner constants, skills, name lists. */
class PeopleConfig(
    val speedTiles: Double, val carry: Int, val plannerInterval: Double, val pause: Double,
    val wanderRadius: Int, val wanderPauseMin: Double, val wanderPauseMax: Double,
    val searchRadius: Int, val reservationTimeout: Double, val blacklistSeconds: Double,
    val stockWood: Int, val stockStone: Int, val wreckCap: Int,
    val skills: SkillsConfig,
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
            val sk = v.obj(root, "skills")
            val curve = v.obj(sk, "curve")
            val sl = v.arr(sk, "list")
            val skills = SkillsConfig(
                v.int(sk, "maxLevel"), v.num(curve, "base"), v.num(curve, "factor"), v.num(curve, "power"),
                v.num(sk, "speedPerLevel"),
                (0 until sl.length()).map { i -> val o = v.objAt(sl, i); SkillDef(v.str(o, "id"), v.str(o, "name"), v.int(o, "xp")) },
            )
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
                skills,
                list("male"), list("female"),
            )
            if (c.speedTiles <= 0.0 || c.speedTiles > 20.0) v.fail("bad speed")
            if (c.carry < 1 || c.carry > 100) v.fail("bad carry")
            if (c.plannerInterval < 0.05 || c.pause > 60.0) v.fail("bad timing")
            if (c.wanderPauseMax < c.wanderPauseMin) v.fail("wander pause range")
            if (c.searchRadius < 1 || c.searchRadius > 200 || c.wanderRadius < 1 || c.wanderRadius > 50) v.fail("bad radius")
            if (c.wreckCap < 1) v.fail("bad wreckCap")
            checkSkills(v, skills)
            return c
        }

        private fun checkSkills(v: Jv, s: SkillsConfig) {
            if (s.maxLevel < 2 || s.maxLevel > 255) v.fail("skills.maxLevel must be 2..255")
            if (s.base < 1.0 || s.base > 1e6 || s.factor > 1e6 || s.power > 4.0) v.fail("bad skills.curve")
            if (s.speedPerLevel > 0.01) v.fail("skills.speedPerLevel must be 0..0.01")
            if (s.list.size > SkillsConfig.MAX_SKILLS) v.fail("too many skills (max ${SkillsConfig.MAX_SKILLS})")
            if (s.list.map { it.id }.take(SkillsConfig.REQUIRED.size) != SkillsConfig.REQUIRED) v.fail("skills must start with ${SkillsConfig.REQUIRED}")
            if (s.list.map { it.id }.toSet().size != s.list.size) v.fail("duplicate skill id")
            if (s.list.any { it.name.isBlank() || it.xp < 1 || it.xp > 1000 }) v.fail("bad skill name or xp")
            var total = 0L
            for (l in 1 until s.maxLevel) total += s.stepCost(l)
            if (total > 1_000_000_000L) v.fail("skills curve is too steep")
        }
    }
}
