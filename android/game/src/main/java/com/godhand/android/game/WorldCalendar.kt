package com.godhand.android.game

import com.godhand.android.content.CalendarConfig

/**
 * The one world calendar (GAME_DESIGN 2.5): day, hour, year, season as a counter. Pure math over the sim's
 * `worldSeconds` (real seconds of play at x1, a Double so that long runs do not lose precision).
 */
class WorldCalendar(val cfg: CalendarConfig) {
    private val offset = cfg.startHour / 24.0 * cfg.dayLength

    /** Days since the start, first day = 1. */
    fun day(seconds: Double): Int = Math.floor((seconds + offset) / cfg.dayLength).toInt() + 1

    /** Hour of the day, 0 <= h < 24. */
    fun hour(seconds: Double): Double {
        val f = ((seconds + offset) / cfg.dayLength) % 1.0
        return f * 24.0
    }

    /** Year, first year = 1. */
    fun year(day: Int): Int = (day - 1) / cfg.daysPerYear + 1

    /** Season 0..3 (counter only until Stage 7). */
    fun season(day: Int): Int = ((day - 1) % cfg.daysPerYear) / (cfg.daysPerYear / 4)

    /** World seconds at which the given [hour] of the day after [seconds] (or the same day if still ahead) comes. */
    fun nextTimeOfDay(seconds: Double, hour: Double): Double {
        val dayLen = cfg.dayLength
        val now = hour(seconds)
        var ahead = (hour - now) / 24.0 * dayLen
        if (ahead <= 1e-6) ahead += dayLen
        return seconds + ahead
    }

    /** "День 12 · 14:05", with the year after the first one. */
    fun label(seconds: Double): String {
        val d = day(seconds)
        val h = hour(seconds)
        val hh = h.toInt()
        val mm = ((h - hh) * 60.0).toInt()
        val y = year(d)
        return "День $d · %02d:%02d".format(hh, mm) + if (y > 1) " · рік $y" else ""
    }
}
