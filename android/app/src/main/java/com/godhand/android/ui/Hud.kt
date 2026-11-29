package com.godhand.android.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/** Speed buttons (pause, x1, x2, x5) and the menu button. More panels arrive in later steps. */
class Hud {
    private val speedRects = Array(4) { RectF() }
    private val menuRect = RectF()
    private val speeds = intArrayOf(0, 1, 2, 5)
    private val labels = arrayOf("II", "x1", "x2", "x5")

    fun layout(w: Int, h: Int) {
        for (i in 0 until 4) speedRects[i].set(w - 16f - (4 - i) * 112f + 8f, 16f, w - 16f - (4 - i) * 112f + 112f, 86f)
        menuRect.set(16f, 60f, 176f, 130f)
    }

    fun draw(c: Canvas, p: Paint, speed: Int) {
        for (i in 0 until 4) UiStyle.button(c, p, speedRects[i], labels[i], active = speeds[i] == speed)
        UiStyle.button(c, p, menuRect, "Меню")
    }

    /** New speed if a speed button was hit, else -1. */
    fun hitSpeed(x: Float, y: Float): Int {
        for (i in 0 until 4) if (speedRects[i].contains(x, y)) return speeds[i]
        return -1
    }

    fun hitMenu(x: Float, y: Float) = menuRect.contains(x, y)
}
