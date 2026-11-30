package com.godhand.android.game

import com.godhand.android.content.SkillsConfig

/** Skill slots reserved per person. A new skill is one more entry in people.json (up to this many) plus one addXp call at its action. */
const val SKILL_CAP = SkillsConfig.MAX_SKILLS
const val SK_WOOD = 0
const val SK_STONE = 1
const val SK_BUILD = 2

/**
 * Experience curve of skills (GAME_DESIGN 4.4a). Level 1 needs 0 xp. Going from level L to L+1 costs
 * `round(base + factor * L^power)`. All numbers and the top level live in people.json ("skills"): the cap is not repeated in code.
 */
class SkillCurve(cfg: SkillsConfig) {
    val maxLevel = cfg.maxLevel
    /** Total xp needed to reach a level: at[1] = 0, at[maxLevel] = [total]. Index 0 is unused. */
    private val need = IntArray(maxLevel + 1)

    init {
        for (l in 1 until maxLevel) need[l + 1] = need[l] + cfg.stepCost(l).toInt()
    }

    val total: Int get() = need[maxLevel]

    fun at(level: Int): Int = need[level.coerceIn(1, maxLevel)]

    /** Xp needed to go from [level] to the next one (0 at the top). */
    fun step(level: Int): Int = if (level >= maxLevel) 0 else need[level + 1] - need[level]

    /** Level for a total amount of xp. */
    fun levelOf(xp: Int): Int {
        var lo = 1; var hi = maxLevel
        while (lo < hi) { val mid = (lo + hi + 1) ushr 1; if (need[mid] <= xp) lo = mid else hi = mid - 1 }
        return lo
    }
}
