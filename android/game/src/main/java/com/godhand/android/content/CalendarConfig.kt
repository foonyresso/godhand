package com.godhand.android.content

import org.json.JSONObject

/** One key colour of the day light: at [hour] (0..24) the whole frame is multiplied by [color]. */
class LightKey(val hour: Double, val color: Int)

/**
 * The world calendar and day/night look (world.json, key "calendar"; the key is optional, defaults below).
 * [dayLength]: real seconds of one game day at x1. A year has [daysPerYear] days (4 equal seasons: a counter only).
 * [startHour]: hour of the day when a new run starts. [autosaveDays]: a background save every this many game days.
 * [light]: key colours over 24 hours, linear in between, wrapping around midnight.
 */
class CalendarConfig(
    val dayLength: Double, val daysPerYear: Int, val startHour: Double, val autosaveDays: Int, val light: List<LightKey>,
) {
    companion object {
        val DEFAULT = CalendarConfig(
            60.0, 28, 8.0, 3,
            listOf(
                LightKey(0.0, 0xFF4B5A8F.toInt()), LightKey(5.0, 0xFF4B5A8F.toInt()), LightKey(6.5, 0xFFE0A890.toInt()),
                LightKey(8.0, 0xFFFFFFFF.toInt()), LightKey(17.0, 0xFFFFFFFF.toInt()), LightKey(19.0, 0xFFFFB98A.toInt()),
                LightKey(21.0, 0xFF4B5A8F.toInt()),
            ),
        )

        fun parse(root: JSONObject, v: Jv): CalendarConfig {
            if (!root.has("calendar")) return DEFAULT
            val c = v.obj(root, "calendar")
            val dayLength = v.num(c, "dayLength")
            val daysPerYear = v.int(c, "daysPerYear")
            val startHour = v.num(c, "startHour")
            val autosaveDays = v.int(c, "autosaveDays")
            if (dayLength < 5.0 || dayLength > 3600.0) v.fail("calendar.dayLength must be 5..3600 seconds")
            if (daysPerYear < 4 || daysPerYear > 400 || daysPerYear % 4 != 0) v.fail("calendar.daysPerYear must be a multiple of 4 (4..400)")
            if (startHour >= 24.0) v.fail("calendar.startHour must be below 24")
            if (autosaveDays < 1 || autosaveDays > 100) v.fail("calendar.autosaveDays must be 1..100")
            val la = v.arr(c, "light")
            if (la.length() < 2) v.fail("calendar.light needs at least 2 keys")
            val keys = (0 until la.length()).map { i ->
                val o = v.objAt(la, i)
                val h = v.num(o, "hour")
                if (h >= 24.0) v.fail("light hour must be below 24")
                LightKey(h, v.color(v.str(o, "color")))
            }
            for (i in 1 until keys.size) if (keys[i].hour <= keys[i - 1].hour) v.fail("light hours must increase")
            return CalendarConfig(dayLength, daysPerYear, startHour, autosaveDays, keys)
        }
    }
}
