package com.godhand.android.ui

import android.graphics.Canvas
import android.graphics.Color
import android.view.MotionEvent
import android.graphics.Paint
import android.graphics.RectF
import com.godhand.android.game.GameSim
import com.godhand.android.game.KIND_COUNT
import com.godhand.android.game.PersonInfo

/**
 * The stock window: every resource with its amount, in a scrollable grid (one column on a narrow screen).
 * Opens from the "Склад" button. The HUD itself only keeps a couple of key counters, so any number
 * of resources fits here.
 */
class StockWindow {
    var open = false
    private val win = RectF()
    private val closeBtn = RectF()
    private val list = RectF()
    private var scroll = 0f
    private var maxScroll = 0f
    private var downY = 0f
    private var lastY = 0f
    private var moved = false
    private val cell = RectF()

    private companion object { const val PAD = 20f; const val CELL_H = 84f; const val GAP = 12f; const val TITLE_H = 90f }

    fun layout(w: Int, h: Int) {
        val ww = minOf(w - 48f, 920f); val wh = minOf(h - 48f, 760f)
        win.set((w - ww) / 2f, (h - wh) / 2f, (w + ww) / 2f, (h + wh) / 2f)
        closeBtn.set(win.right - 190f, win.top + 14f, win.right - PAD, win.top + 74f)
        list.set(win.left + PAD, win.top + TITLE_H, win.right - PAD, win.bottom - 64f)
    }

    private fun columns() = if (list.width() >= 640f) 2 else 1
    private fun rows(n: Int) = (n + columns() - 1) / columns()

    private fun updateScrollLimit(n: Int) {
        val content = rows(n) * (CELL_H + GAP) - GAP
        maxScroll = maxOf(0f, content - list.height())
        scroll = scroll.coerceIn(0f, maxScroll)
    }

    /** Touch handling while open: always consumed. */
    fun onTouch(e: MotionEvent) {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downY = e.y; lastY = e.y; moved = false }
            MotionEvent.ACTION_MOVE -> {
                if (Math.abs(e.y - downY) > 20f) moved = true
                if (moved) { scroll = (scroll - (e.y - lastY)).coerceIn(0f, maxScroll) }
                lastY = e.y
            }
            MotionEvent.ACTION_UP -> if (!moved && (closeBtn.contains(e.x, e.y) || !win.contains(e.x, e.y))) open = false
        }
    }

    fun draw(c: Canvas, p: Paint, sim: GameSim, w: Int, h: Int) {
        val n = KIND_COUNT - 1
        updateScrollLimit(n)
        p.style = Paint.Style.FILL
        p.color = Color.argb(140, 0, 0, 0)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        UiStyle.panel(c, p, win.left, win.top, win.right, win.bottom)
        p.color = Color.WHITE
        p.textAlign = Paint.Align.LEFT
        p.textSize = 44f
        c.drawText("Склад", win.left + PAD, win.top + 62f, p)
        UiStyle.button(c, p, closeBtn, "Закрити", size = 28f)

        val cols = columns()
        val cw = (list.width() - GAP * (cols - 1)) / cols
        c.save()
        c.clipRect(list)
        for (k in 1 until KIND_COUNT) {
            val i = k - 1
            val x = list.left + (i % cols) * (cw + GAP)
            val y = list.top + (i / cols) * (CELL_H + GAP) - scroll
            if (y + CELL_H < list.top || y > list.bottom) continue
            cell.set(x, y, x + cw, y + CELL_H)
            p.style = Paint.Style.FILL
            p.color = Color.argb(150, 40, 48, 64)
            c.drawRoundRect(cell, 14f, 14f, p)
            p.color = PersonInfo.resourceColor(k)
            c.drawRoundRect(x + 14f, y + 16f, x + 66f, y + 68f, 8f, 8f, p)
            val amount = sim.stock[k]
            p.textAlign = Paint.Align.LEFT
            p.textSize = 32f
            p.color = Color.WHITE
            c.drawText(PersonInfo.resourceName(k), x + 82f, y + 54f, p)
            p.textAlign = Paint.Align.RIGHT
            p.textSize = 38f
            p.color = if (amount > 0) Color.rgb(255, 230, 150) else Color.GRAY
            c.drawText(amount.toString(), x + cw - 18f, y + 56f, p)
        }
        c.restore()
        p.textAlign = Paint.Align.LEFT
        p.textSize = 24f
        p.color = Color.rgb(190, 190, 200)
        c.drawText("Видів: $n. Ліміт кожного: ${sim.pcfg.wreckCap}. Гортайте пальцем.", win.left + PAD, win.bottom - 24f, p)
    }
}
