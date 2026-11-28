package com.godhand.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.Choreographer
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View

enum class Tool(val label: String) { BLUE("Дім синіх"), RED("Дім червоних"), METEOR("Метеорит") }

class GameView(context: Context, private val updater: Updater) : View(context), Choreographer.FrameCallback {
    private val world = World()
    private var tool = Tool.BLUE
    private var camX = WORLD_W / 2
    private var camY = WORLD_H / 2
    private var zoom = 1f
    private var last = 0L
    private var running = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val blue = Color.rgb(70, 130, 230)
    private val red = Color.rgb(220, 70, 70)
    private val buttons = Tool.values().map { RectF() }
    private val clearBtn = RectF()
    private val updateBtn = RectF()

    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            zoom = (zoom * d.scaleFactor).coerceIn(0.4f, 3f)
            return true
        }
    })
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false

    fun start() {
        if (running) return
        running = true
        last = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() { running = false }

    override fun doFrame(nanos: Long) {
        if (!running) return
        if (last != 0L) world.update(((nanos - last) / 1e9f).coerceAtMost(0.05f))
        last = nanos
        invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun toWorldX(sx: Float) = (sx - width / 2f) / zoom + camX
    private fun toWorldY(sy: Float) = (sy - height / 2f) / zoom + camY

    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaler.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y; moved = false
            }
            MotionEvent.ACTION_MOVE -> if (e.pointerCount == 1 && !scaler.isInProgress) {
                if (Math.hypot((e.x - downX).toDouble(), (e.y - downY).toDouble()) > 24) moved = true
                if (moved) {
                    camX -= (e.x - lastX) / zoom
                    camY -= (e.y - lastY) / zoom
                }
                lastX = e.x; lastY = e.y
            } else moved = true
            MotionEvent.ACTION_UP -> if (!moved) tap(e.x, e.y)
        }
        return true
    }

    private fun tap(sx: Float, sy: Float) {
        if (clearBtn.contains(sx, sy)) { world.clear(); return }
        if (updateBtn.contains(sx, sy)) {
            if (updater.state == UpdateState.READY) updater.install() else updater.check()
            return
        }
        buttons.forEachIndexed { i, r -> if (r.contains(sx, sy)) { tool = Tool.values()[i]; return } }
        val wx = toWorldX(sx)
        val wy = toWorldY(sy)
        if (wx !in 0f..WORLD_W || wy !in 0f..WORLD_H) return
        when (tool) {
            Tool.BLUE -> world.addHouse(wx, wy, 0)
            Tool.RED -> world.addHouse(wx, wy, 1)
            Tool.METEOR -> world.meteor(wx, wy)
        }
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.rgb(12, 20, 40))
        c.save()
        c.translate(width / 2f, height / 2f)
        c.scale(zoom, zoom)
        c.translate(-camX, -camY)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(46, 90, 60)
        c.drawRect(0f, 0f, WORLD_W, WORLD_H, paint)
        for (h in world.houses) {
            paint.color = if (h.team == 0) blue else red
            c.drawRect(h.x - 14, h.y - 14, h.x + 14, h.y + 14, paint)
        }
        for (u in world.units) {
            paint.color = if (u.team == 0) blue else red
            c.drawCircle(u.x, u.y, 5f, paint)
        }
        for (b in world.blasts) {
            paint.color = Color.argb(((1f - b.age / 0.6f) * 220).toInt(), 255, 170, 40)
            c.drawCircle(b.x, b.y, 20f + b.age * 120f, paint)
        }
        c.restore()
        drawToolbar(c)
    }

    private fun drawToolbar(c: Canvas) {
        val w = 220f
        val h = 90f
        var x = 16f
        val y = height - h - 16f
        paint.textSize = 30f
        paint.textAlign = Paint.Align.CENTER
        Tool.values().forEachIndexed { i, t ->
            buttons[i].set(x, y, x + w, y + h)
            paint.color = if (t == tool) Color.rgb(240, 200, 80) else Color.argb(200, 30, 30, 40)
            c.drawRoundRect(buttons[i], 16f, 16f, paint)
            paint.color = if (t == tool) Color.BLACK else Color.WHITE
            c.drawText(t.label, buttons[i].centerX(), buttons[i].centerY() + 10f, paint)
            x += w + 12f
        }
        clearBtn.set(width - 196f, y, width - 16f, y + h)
        paint.color = Color.argb(200, 90, 30, 30)
        c.drawRoundRect(clearBtn, 16f, 16f, paint)
        paint.color = Color.WHITE
        c.drawText("Очистити", clearBtn.centerX(), clearBtn.centerY() + 10f, paint)
        paint.textAlign = Paint.Align.LEFT
        c.drawText("Юніти: ${world.units.size}", 20f, 44f, paint)
        drawUpdater(c)
    }

    private fun drawUpdater(c: Canvas) {
        updateBtn.set(width - 236f, 16f, width - 16f, 86f)
        paint.color = Color.argb(200, 30, 30, 40)
        c.drawRoundRect(updateBtn, 16f, 16f, paint)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 28f
        c.drawText("Оновити (v${BuildConfig.VERSION_CODE})", updateBtn.centerX(), updateBtn.centerY() + 10f, paint)
        val text = when (updater.state) {
            UpdateState.CHECKING -> "Перевірка оновлень…"
            UpdateState.DOWNLOADING -> "Завантаження v${updater.newVersion}: ${(updater.progress * 100).toInt()}%"
            UpdateState.READY -> "Оновлення v${updater.newVersion} готове. Натисни «Оновити»"
            UpdateState.UP_TO_DATE -> "Остання версія"
            UpdateState.ERROR -> "Помилка оновлення: ${updater.message}"
            else -> return
        }
        paint.textSize = 26f
        c.drawText(text, width / 2f, 40f, paint)
        if (updater.state == UpdateState.DOWNLOADING) {
            val l = width / 2f - 250f
            paint.color = Color.argb(180, 0, 0, 0)
            c.drawRoundRect(l, 54f, l + 500f, 74f, 10f, 10f, paint)
            paint.color = Color.rgb(240, 200, 80)
            c.drawRoundRect(l, 54f, l + 500f * updater.progress, 74f, 10f, 10f, paint)
        }
    }
}
