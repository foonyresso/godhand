package com.godhand.android.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

/** Shared drawing helpers for buttons and panels (one look everywhere). */
object UiStyle {
    private val bg = Color.argb(200, 30, 30, 40)
    private val bgActive = Color.rgb(240, 200, 80)
    private val bgDisabled = Color.argb(120, 40, 40, 50)

    fun button(c: Canvas, p: Paint, r: RectF, label: String, active: Boolean = false, enabled: Boolean = true, size: Float = 26f) {
        p.style = Paint.Style.FILL
        p.color = if (!enabled) bgDisabled else if (active) bgActive else bg
        c.drawRoundRect(r, 16f, 16f, p)
        p.color = if (!enabled) Color.GRAY else if (active) Color.BLACK else Color.WHITE
        p.textAlign = Paint.Align.CENTER
        p.textSize = size
        c.drawText(label, r.centerX(), r.centerY() + size * 0.35f, p)
    }

    fun panel(c: Canvas, p: Paint, l: Float, t: Float, r: Float, b: Float) {
        p.style = Paint.Style.FILL
        p.color = Color.argb(170, 15, 20, 30)
        c.drawRoundRect(l, t, r, b, 14f, 14f, p)
    }
}
