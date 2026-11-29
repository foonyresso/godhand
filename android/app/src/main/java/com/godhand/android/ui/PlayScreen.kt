package com.godhand.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import com.godhand.android.Screen
import com.godhand.android.Updater

/** Нова гра на карті. Поки заглушка: наступні кроки Stage 1 додають карту, людей і будівлі. */
class PlayScreen(context: Context, private val updater: Updater, private val goMenu: () -> Unit) : Screen {
    private var w = 0
    private var h = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun resize(w: Int, h: Int) { this.w = w; this.h = h }
    override fun update(dt: Float) {}

    override fun draw(c: Canvas) {
        c.drawColor(Color.rgb(24, 40, 30))
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 40f
        c.drawText("Нова гра: скоро", w / 2f, h / 2f, paint)
        updater.statusText()?.let {
            paint.textSize = 26f
            c.drawText(it, w / 2f, h / 2f + 50f, paint)
        }
    }

    override fun onTouch(e: MotionEvent) {
        if (e.actionMasked == MotionEvent.ACTION_UP && e.y < 120f && e.x < 200f) goMenu()
    }
}
