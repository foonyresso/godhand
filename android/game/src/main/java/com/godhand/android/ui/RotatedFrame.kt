package com.godhand.android.ui

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Surface
import android.view.View
import android.view.ViewGroup

/** Кут повороту картинки (градуси), щоб вона лишалась горизонтальною. 0, якщо екран уже широкий. */
fun contentRotation(w: Int, h: Int, displayRotation: Int): Int = when {
    h <= w -> 0
    displayRotation == Surface.ROTATION_270 || displayRotation == Surface.ROTATION_180 -> 270
    else -> 90
}

/**
 * Тримає гру горизонтальною. Телефон може бути в будь-якій орієнтації: у портреті ми віддаємо грі
 * горизонтальне полотно (висота x ширина) і повертаємо його на 90°. Дотик Android перераховує сам.
 */
class RotatedFrame(context: Context, private val child: View) : ViewGroup(context) {
    private var rot = 0
    private val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) {}
        override fun onDisplayRemoved(id: Int) {}
        override fun onDisplayChanged(id: Int) { requestLayout() }
    }

    init { addView(child) }

    @Suppress("DEPRECATION")
    private fun displayRotation(): Int =
        (context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay.rotation

    override fun onAttachedToWindow() { super.onAttachedToWindow(); dm.registerDisplayListener(listener, null) }
    override fun onDetachedFromWindow() { dm.unregisterDisplayListener(listener); super.onDetachedFromWindow() }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val h = MeasureSpec.getSize(hSpec)
        rot = contentRotation(w, h, displayRotation())
        val cw = if (rot == 0) w else h
        val ch = if (rot == 0) h else w
        child.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY))
        setMeasuredDimension(w, h)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val h = b - t
        child.layout(0, 0, child.measuredWidth, child.measuredHeight)
        child.pivotX = 0f
        child.pivotY = 0f
        when (rot) {
            90 -> { child.rotation = 90f; child.translationX = w.toFloat(); child.translationY = 0f }
            270 -> { child.rotation = 270f; child.translationX = 0f; child.translationY = h.toFloat() }
            else -> { child.rotation = 0f; child.translationX = 0f; child.translationY = 0f }
        }
    }
}
