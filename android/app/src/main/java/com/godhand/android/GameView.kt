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

class GameView(context: Context, private val updater: Updater, private val onExit: () -> kotlin.Unit) : View(context), Choreographer.FrameCallback {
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
    private val menuBtn = RectF()
    private val menuButtons = listOf(RectF(), RectF(), RectF())
    private var inMenu = true

    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            // Масштаб навколо центру між пальцями: точка під ним лишається на місці
            val wx = toWorldX(d.focusX)
            val wy = toWorldY(d.focusY)
            zoom = (zoom * d.scaleFactor).coerceIn(0.4f, 3f)
            camX = wx - (d.focusX - width / 2f) / zoom
            camY = wy - (d.focusY - height / 2f) / zoom
            clampCam()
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

    private fun clampCam() {
        camX = camX.coerceIn(0f, WORLD_W)
        camY = camY.coerceIn(0f, WORLD_H)
    }

    fun onBack(): Boolean {
        if (inMenu) return false
        inMenu = true
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (inMenu) {
            if (e.actionMasked == MotionEvent.ACTION_UP) menuTap(e.x, e.y)
            return true
        }
        scaler.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y; moved = false
            }
            // Змінилась кількість пальців: скидаємо опорну точку, інакше карта стрибає
            MotionEvent.ACTION_POINTER_DOWN -> moved = true
            MotionEvent.ACTION_POINTER_UP -> {
                moved = true
                val i = if (e.actionIndex == 0) 1 else 0
                lastX = e.getX(i); lastY = e.getY(i)
            }
            MotionEvent.ACTION_MOVE -> if (e.pointerCount == 1 && !scaler.isInProgress) {
                if (Math.hypot((e.x - downX).toDouble(), (e.y - downY).toDouble()) > 24) moved = true
                if (moved) {
                    camX -= (e.x - lastX) / zoom
                    camY -= (e.y - lastY) / zoom
                    clampCam()
                }
                lastX = e.x; lastY = e.y
            } else moved = true
            MotionEvent.ACTION_UP -> if (!moved) tap(e.x, e.y)
        }
        return true
    }

    private fun menuTap(sx: Float, sy: Float) {
        when (menuButtons.indexOfFirst { it.contains(sx, sy) }) {
            0 -> inMenu = false
            1 -> if (updater.state == UpdateState.READY) updater.install() else updater.check()
            2 -> onExit()
        }
    }

    private fun tap(sx: Float, sy: Float) {
        if (clearBtn.contains(sx, sy)) { world.clear(); return }
        if (menuBtn.contains(sx, sy)) { inMenu = true; return }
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
        if (inMenu) { drawMenu(c); return }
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
            hpBar(c, h.x, h.y - 24f, 40f, h.hp / h.maxHp)
        }
        for (u in world.units) {
            paint.color = if (u.team == 0) blue else red
            c.drawCircle(u.x, u.y, 5f, paint)
            hpBar(c, u.x, u.y - 12f, 16f, u.hp / u.maxHp)
        }
        for (b in world.blasts) {
            paint.color = Color.argb(((1f - b.age / 0.6f) * 220).toInt(), 255, 170, 40)
            c.drawCircle(b.x, b.y, 20f + b.age * 120f, paint)
        }
        c.restore()
        drawToolbar(c)
    }

    private fun hpBar(c: Canvas, x: Float, y: Float, w: Float, f: Float) {
        paint.color = Color.argb(200, 0, 0, 0)
        c.drawRect(x - w / 2 - 1, y - 1, x + w / 2 + 1, y + 4, paint)
        paint.color = Color.rgb(((1 - f) * 255).toInt().coerceIn(0, 255), (f * 220).toInt().coerceIn(0, 220), 40)
        c.drawRect(x - w / 2, y, x - w / 2 + w * f.coerceIn(0f, 1f), y + 3, paint)
    }

    private fun drawMenu(c: Canvas) {
        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.rgb(240, 200, 80)
        paint.textSize = 90f
        c.drawText("GodHand", width / 2f, height * 0.25f, paint)
        val labels = listOf("Грати", "Оновити (v${BuildConfig.VERSION_CODE})", "Вийти")
        paint.textSize = 40f
        labels.forEachIndexed { i, t ->
            val top = height * 0.35f + i * 110f
            menuButtons[i].set(width / 2f - 220f, top, width / 2f + 220f, top + 90f)
            paint.color = Color.argb(220, 30, 30, 50)
            c.drawRoundRect(menuButtons[i], 20f, 20f, paint)
            paint.color = Color.WHITE
            c.drawText(t, width / 2f, top + 58f, paint)
        }
        paint.textSize = 28f
        c.drawText(updateText() ?: "", width / 2f, height * 0.35f + 3 * 110f + 40f, paint)
    }

    private fun updateText(): String? = when (updater.state) {
        UpdateState.CHECKING -> "Перевірка оновлень…"
        UpdateState.DOWNLOADING -> "Завантаження v${updater.newVersion}: ${(updater.progress * 100).toInt()}%"
        UpdateState.READY -> "Оновлення v${updater.newVersion} готове. Натисни «Оновити»"
        UpdateState.UP_TO_DATE -> "Остання версія"
        UpdateState.ERROR -> "Помилка оновлення: ${updater.message}"
        else -> null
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
        menuBtn.set(16f, 60f, 176f, 130f)
        paint.color = Color.argb(200, 30, 30, 40)
        c.drawRoundRect(menuBtn, 16f, 16f, paint)
        paint.color = Color.WHITE
        c.drawText("Меню", menuBtn.centerX(), menuBtn.centerY() + 10f, paint)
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
        val text = updateText() ?: return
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
