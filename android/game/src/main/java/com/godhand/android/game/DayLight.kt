package com.godhand.android.game

import com.godhand.android.content.CalendarConfig

/** Light of the day: the colour the frame is multiplied by, and how dark it is (for fire glow). Pure math, no Android imports. */
object DayLight {
    /** Opaque colour (0xFFRRGGBB) for [hour] 0..24, interpolated between the config keys, wrapping at midnight. */
    fun tint(cfg: CalendarConfig, hour: Double): Int {
        val k = cfg.light
        val n = k.size
        // find the key at or before the hour; before the first key we come from the last key of the previous day
        var i = n - 1
        for (j in 0 until n) if (k[j].hour > hour) { i = j - 1; break }
        val a = k[if (i < 0) n - 1 else i]
        val b = k[(if (i < 0) 0 else i + 1) % n]
        val ah = if (i < 0) a.hour - 24.0 else a.hour
        val bh = if (b.hour <= ah) b.hour + 24.0 else b.hour
        val t = ((hour - ah) / (bh - ah)).coerceIn(0.0, 1.0)
        return mix(a.color, b.color, t)
    }

    /** 0 in full daylight .. 1 in the deepest night, from the brightness of [tint]. */
    fun darkness(color: Int): Float {
        val lum = (((color shr 16) and 255) + ((color shr 8) and 255) + (color and 255)) / 765f
        return (1f - lum).coerceIn(0f, 1f)
    }

    /** Strength 0..1 of the warm fire glow: nothing by day, full at night. */
    fun glow(color: Int): Float = ((darkness(color) - 0.15f) * 3f).coerceIn(0f, 1f)

    private fun mix(a: Int, b: Int, t: Double): Int {
        fun ch(s: Int) = (((a shr s) and 255) + (((b shr s) and 255) - ((a shr s) and 255)) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
