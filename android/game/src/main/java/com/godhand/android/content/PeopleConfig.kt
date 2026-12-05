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

/**
 * Needs (Stage 3): food and tiredness. Rates are per game day; the sim converts them with the calendar's day length.
 * Food is a bar in "days of food": it drains by [foodPerDay] a day, a ration adds [ration] up to [foodMax].
 */
class NeedsConfig(
    val startRations: Int, val foodTarget: Int, val foodUrgent: Int,
    val foodPerDay: Double, val foodMax: Double, val eatBelow: Double, val ration: Double, val eatSeconds: Double,
    val weakSpeed: Double, val starveDays: Double,
    val tirePerDay: Double, val restPerDay: Double, val sleepAbove: Double, val exhausted: Double, val wakeBelow: Double,
    val nightStart: Double, val nightEnd: Double, val goalDays: Int,
)

/**
 * Family (Stage 4), all times in game days. A child is a child for [adultDays] days; the age shown in years runs 0..[adultAge] over
 * that time, then one year per calendar year. A woman can carry a child from [adultAge] to [fertileMaxAge], one at a time, with
 * [birthIntervalDays] between births, only if a free bed place is left and the stock holds [foodReserveDays] days of food for everybody.
 * After [oldAge] a person dies of age with chance [oldDeathPerDay] a day and works at [oldWork] speed.
 * [allowFamilyPairs]: relatives may become a pair (a placeholder: with no newcomers the first family has nobody else; Stage 12 adds relations).
 */
class FamilyConfig(
    val pregnancyDays: Double, val birthIntervalDays: Double, val adultDays: Double, val adultAge: Int, val fertileMaxAge: Int,
    val oldAge: Int, val oldDeathPerDay: Double, val oldWork: Double, val foodReserveDays: Double, val childFood: Double,
    val childScale: Double, val allowFamilyPairs: Boolean, val maxPeople: Int,
) {
    companion object {
        val DEFAULT = FamilyConfig(6.0, 14.0, 24.0, 16, 45, 60, 0.04, 0.7, 14.0, 0.5, 0.65, true, 120)

        fun parse(root: JSONObject, v: Jv): FamilyConfig {
            if (!root.has("family")) return DEFAULT
            val f = v.obj(root, "family")
            val c = FamilyConfig(
                v.num(f, "pregnancyDays"), v.num(f, "birthIntervalDays"), v.num(f, "adultDays"), v.int(f, "adultAge"), v.int(f, "fertileMaxAge"),
                v.int(f, "oldAge"), v.num(f, "oldDeathPerDay"), v.num(f, "oldWork"), v.num(f, "foodReserveDays"), v.num(f, "childFood"),
                v.num(f, "childScale"), v.bool(f, "allowFamilyPairs"), v.int(f, "maxPeople"),
            )
            if (c.pregnancyDays < 0.1 || c.pregnancyDays > 365.0 || c.birthIntervalDays < 0.0 || c.birthIntervalDays > 3650.0) v.fail("bad family times")
            if (c.adultDays < 0.1 || c.adultDays > 3650.0 || c.adultAge < 1 || c.adultAge > 40) v.fail("bad family adult age")
            if (c.fertileMaxAge <= c.adultAge || c.fertileMaxAge > 120 || c.oldAge <= c.adultAge || c.oldAge > 120) v.fail("bad family ages")
            if (c.oldDeathPerDay < 0.0 || c.oldDeathPerDay > 1.0 || c.oldWork < 0.05 || c.oldWork > 1.0) v.fail("bad family old age")
            if (c.foodReserveDays < 0.0 || c.foodReserveDays > 365.0 || c.childFood < 0.0 || c.childFood > 1.0) v.fail("bad family food")
            if (c.childScale < 0.3 || c.childScale > 1.0 || c.maxPeople < 2 || c.maxPeople > 1000) v.fail("bad family limits")
            return c
        }
    }
}

/** people.json: speed, carry, work and planner constants, skills, name lists. */
class PeopleConfig(
    val speedTiles: Double, val carry: Int, val plannerInterval: Double, val pause: Double,
    val wanderRadius: Int, val wanderPauseMin: Double, val wanderPauseMax: Double,
    val searchRadius: Int, val reservationTimeout: Double, val blacklistSeconds: Double,
    val stockWood: Int, val stockStone: Int, val wreckCap: Int,
    val needs: NeedsConfig,
    val skills: SkillsConfig,
    val family: FamilyConfig,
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
            val nd = v.obj(root, "needs")
            val needs = NeedsConfig(
                v.int(nd, "startRations"), v.int(nd, "foodTarget"), v.int(nd, "foodUrgent"),
                v.num(nd, "foodPerDay"), v.num(nd, "foodMax"), v.num(nd, "eatBelow"), v.num(nd, "ration"), v.num(nd, "eatSeconds"),
                v.num(nd, "weakSpeed"), v.num(nd, "starveDays"),
                v.num(nd, "tirePerDay"), v.num(nd, "restPerDay"), v.num(nd, "sleepAbove"), v.num(nd, "exhausted"), v.num(nd, "wakeBelow"),
                v.num(nd, "nightStart"), v.num(nd, "nightEnd"), v.int(nd, "goalDays"),
            )
            checkNeeds(v, needs)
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
                needs, skills, FamilyConfig.parse(root, v),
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

        private fun checkNeeds(v: Jv, n: NeedsConfig) {
            if (n.startRations > 1000 || n.foodTarget > 1000 || n.foodUrgent > n.foodTarget) v.fail("bad needs rations")
            if (n.foodPerDay > 20.0 || n.foodMax < 0.5 || n.foodMax > 10.0 || n.eatBelow >= n.foodMax) v.fail("bad needs food")
            if (n.ration <= 0.0 || n.ration > n.foodMax || n.eatSeconds > 60.0) v.fail("bad needs ration")
            if (n.weakSpeed < 0.05 || n.weakSpeed > 1.0 || n.starveDays < 0.1 || n.starveDays > 365.0) v.fail("bad needs weakness")
            if (n.tirePerDay > 20.0 || n.restPerDay < 0.1 || n.restPerDay > 50.0) v.fail("bad needs sleep")
            if (n.sleepAbove >= 1.0 || n.exhausted > 1.0 || n.wakeBelow >= 1.0) v.fail("bad needs thresholds")
            if (n.nightStart >= 24.0 || n.nightEnd >= 24.0 || n.goalDays < 1) v.fail("bad needs hours")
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
