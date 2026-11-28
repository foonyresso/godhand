package com.godhand.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.Choreographer
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

enum class Tool(val label: String) { BLUE("Дім синіх"), RED("Дім червоних"), METEOR("Метеорит") }

class GameView(context: Context, private val updater: Updater, private val onExit: () -> kotlin.Unit) :
    View(context), Choreographer.FrameCallback {

    private val world = World()
    private var tool = Tool.BLUE
    private var camX = WORLD_W / 2
    private var camY = WORLD_H / 2
    private var zoom = 0.5f
    private var last = 0L
    private var running = false
    private var fps = 60f
    private var inMenu = true
    var crash: String? = null // текст краша з минулого запуску

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixelPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }
    private val dst = RectF()
    private val blue = Color.rgb(70, 130, 230)
    private val red = Color.rgb(220, 70, 70)

    // кнопки: 0..2 інструменти, 3 і 4 висадка армій
    private val labels = arrayOf("Дім синіх", "Дім червоних", "Метеорит", "1000 на 1000", "5000 на 5000")
    private val buttons = Array(5) { RectF() }
    private val clearBtn = RectF()
    private val updateBtn = RectF()
    private val menuBtn = RectF()
    private val menuButtons = listOf(RectF(), RectF(), RectF())

    // буфери для малювання (виділені один раз)
    private val vis = IntArray(MAX_UNITS)
    private val order = IntArray(MAX_UNITS)
    private val bucketPos = IntArray(BUCKETS + 2)
    private val pts = Array(2) { FloatArray(MAX_UNITS * 2) }
    private val lodCount = IntArray(2)
    private val ground: Bitmap = buildGround()

    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            // масштаб навколо центру між пальцями: точка під ним лишається на місці
            val wx = toWorldX(d.focusX)
            val wy = toWorldY(d.focusY)
            zoom = (zoom * d.scaleFactor).coerceIn(0.15f, 4f)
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

    companion object {
        const val BUCKETS = 260 // рядки по 8 одиниць для сортування за y
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (ow == 0) zoom = (w / WORLD_W).coerceIn(0.15f, 1f)
    }

    fun start() {
        if (running) return
        running = true
        last = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() { running = false }

    override fun doFrame(nanos: Long) {
        if (!running) return
        if (last != 0L) {
            val dt = ((nanos - last) / 1e9f)
            if (!inMenu) world.update(dt.coerceAtMost(0.05f))
            if (dt > 0f) fps += (1f / dt - fps) * 0.05f
        }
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

    // ================= ввід =================

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (crash != null) {
            if (e.actionMasked == MotionEvent.ACTION_UP) crash = null
            return true
        }
        if (inMenu) {
            if (e.actionMasked == MotionEvent.ACTION_UP) menuTap(e.x, e.y)
            return true
        }
        scaler.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y; moved = false
            }
            // змінилась кількість пальців: скидаємо опорну точку, інакше карта стрибає
            MotionEvent.ACTION_POINTER_DOWN -> moved = true
            MotionEvent.ACTION_POINTER_UP -> {
                moved = true
                val i = if (e.actionIndex == 0) 1 else 0
                lastX = e.getX(i); lastY = e.getY(i)
            }
            MotionEvent.ACTION_MOVE -> if (e.pointerCount == 1 && !scaler.isInProgress) {
                if (hypot(e.x - downX, e.y - downY) > 24f) moved = true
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
        val b = buttons.indexOfFirst { it.contains(sx, sy) }
        if (b in 0..2) { tool = Tool.values()[b]; return }
        if (b == 3) { world.spawnArmy(0, 1000); world.spawnArmy(1, 1000); return }
        if (b == 4) { world.spawnArmy(0, 5000); world.spawnArmy(1, 5000); return }
        val wx = toWorldX(sx)
        val wy = toWorldY(sy)
        if (wx !in 0f..WORLD_W || wy !in 0f..WORLD_H) return
        when (tool) {
            Tool.BLUE -> world.addHouse(wx, wy, 0)
            Tool.RED -> world.addHouse(wx, wy, 1)
            Tool.METEOR -> world.meteor(wx, wy)
        }
    }

    // ================= малювання =================

    private fun buildGround(): Bitmap {
        val w = 160
        val h = 100
        val px = IntArray(w * h)
        var s = 12345
        fun r(): Int { s = s * 1103515245 + 12345; return (s ushr 16) and 0x7fff }
        for (y in 0 until h) for (x in 0 until w) {
            val edge = minOf(x, y, w - 1 - x, h - 1 - y)
            px[y * w + x] = when {
                edge < 2 -> Color.rgb(216, 197, 138)
                else -> {
                    val n = r() % 100
                    when {
                        n < 8 -> Color.rgb(58, 108, 66)
                        n < 14 -> Color.rgb(78, 132, 78)
                        n == 14 -> Color.rgb(236, 220, 120) // квіточка
                        n == 15 -> Color.rgb(230, 150, 180)
                        else -> Color.rgb(66, 118, 70)
                    }
                }
            }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.rgb(30, 70, 120))
        val cr = crash
        if (cr != null) {
            paint.style = Paint.Style.FILL
            paint.textAlign = Paint.Align.LEFT
            paint.textSize = 24f
            paint.color = Color.WHITE
            c.drawText("Минулого разу гра впала. Торкнись екрана, щоб продовжити. Помилка:", 20f, 40f, paint)
            var y = 76f
            for (line in cr.lineSequence().take(18)) { c.drawText(line.take(110), 20f, y, paint); y += 30f }
            return
        }
        if (inMenu) { drawMenu(c); return }
        c.save()
        c.translate(width / 2f, height / 2f)
        c.scale(zoom, zoom)
        c.translate(-camX, -camY)
        dst.set(0f, 0f, WORLD_W, WORLD_H)
        c.drawBitmap(ground, null, dst, pixelPaint)
        drawHouses(c)
        drawUnits(c)
        drawEffects(c)
        c.restore()
        drawToolbar(c)
    }

    private fun drawHouses(c: Canvas) {
        val atlas = Sprites.atlas
        val src = Sprites.src
        if (src.isEmpty()) return
        for (h in 0 until MAX_HOUSES) {
            if (!world.hAlive[h]) continue
            val x = world.hX[h]; val y = world.hY[h]
            dst.set(x - 16f, y - 30f, x + 16f, y + 2f)
            c.drawBitmap(atlas, src[Sprites.houseIndex(world.hTeam[h])], dst, pixelPaint)
            hpBar(c, x, y - 34f, 36f, world.hHp[h] / Stats.HOUSE_HP)
        }
    }

    private fun drawUnits(c: Canvas) {
        val atlas = Sprites.atlas
        val src = Sprites.src
        if (src.isEmpty()) return
        val halfW = width / 2f / zoom + 24f
        val halfH = height / 2f / zoom + 24f
        val l = camX - halfW; val r = camX + halfW
        val t = camY - halfH; val b = camY + halfH
        var n = 0
        for (i in 0 until world.hi) {
            if (!world.ualive[i]) continue
            val x = world.ux[i]; val y = world.uy[i]
            if (x < l || x > r || y < t || y > b) continue
            vis[n++] = i
        }
        val sizePx = Sprites.CELL * zoom
        if (sizePx < 5f) {
            // далекий масштаб: замість спрайтів малюємо точки (дві команди, два виклики)
            val cnt = lodCount
            cnt[0] = 0; cnt[1] = 0
            for (k in 0 until n) {
                val i = vis[k]; val tm = world.uteam[i]
                pts[tm][cnt[tm]++] = world.ux[i]; pts[tm][cnt[tm]++] = world.uy[i] - 6f
            }
            paint.strokeCap = Paint.Cap.SQUARE
            paint.strokeWidth = maxOf(6f, 3f / zoom)
            paint.isAntiAlias = false
            paint.color = blue; c.drawPoints(pts[0], 0, cnt[0], paint)
            paint.color = red; c.drawPoints(pts[1], 0, cnt[1], paint)
            paint.isAntiAlias = true
            return
        }
        // сортування за y лічильником (дорогі й далекі малюються першими)
        java.util.Arrays.fill(bucketPos, 0)
        for (k in 0 until n) bucketPos[(world.uy[vis[k]] / 8f).toInt().coerceIn(0, BUCKETS) + 1]++
        for (k in 0..BUCKETS) bucketPos[k + 1] += bucketPos[k]
        for (k in 0 until n) {
            val i = vis[k]
            order[bucketPos[(world.uy[i] / 8f).toInt().coerceIn(0, BUCKETS)]++] = i
        }
        val bars = sizePx >= 9f
        paint.style = Paint.Style.FILL
        for (k in 0 until n) {
            val i = order[k]
            val kind = world.ukind[i]
            val atk = world.uatk[i] > 0f
            val bob = if (world.umoving[i]) abs(sin(world.uphase[i])) * 3.5f else 0f
            val lunge = if (atk && kind == KNIGHT) (if (world.uface[i] == 0) 2f else -2f) else 0f
            val x = world.ux[i] + lunge
            val y = world.uy[i] - bob
            dst.set(x - 8f, y - 15f, x + 8f, y + 1f)
            c.drawBitmap(
                atlas,
                src[Sprites.index(world.uface[i], world.uteam[i], kind, world.uvar[i], if (atk) 1 else 0)],
                dst, pixelPaint
            )
            if (bars) {
                val max = Stats.HP[kind] * world.umul[i]
                if (world.uhp[i] < max) hpBar(c, x, y - 19f, 12f, world.uhp[i] / max)
            }
        }
    }

    private fun drawEffects(c: Canvas) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        for (p in 0 until MAX_PROJ) {
            if (!world.pAlive[p]) continue
            val f = world.pT[p] / world.pDur[p]
            val x = world.pSx[p] + (world.pTx[p] - world.pSx[p]) * f
            val dx = world.pTx[p] - world.pSx[p]
            val dy = world.pTy[p] - world.pSy[p]
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            val y = world.pSy[p] + dy * f - sin(f * 3.1416f) * len * 0.12f
            if (world.pMagic[p]) {
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(120, 60, 200, 255); c.drawCircle(x, y, 5f, paint)
                paint.color = Color.rgb(180, 240, 255); c.drawCircle(x, y, 2.5f, paint)
                paint.style = Paint.Style.STROKE
            } else {
                paint.color = Color.rgb(230, 220, 190)
                c.drawLine(x, y, x - dx / len * 6f, y - dy / len * 6f, paint)
            }
        }
        paint.style = Paint.Style.FILL
        for (s in 0 until MAX_SPARKS) {
            if (world.sLife[s] <= 0f) continue
            paint.color = when (world.sCol[s]) {
                0 -> Color.rgb(255, 224, 138)
                1 -> Color.rgb(127, 224, 255)
                else -> Color.rgb(255, 106, 58)
            }
            c.drawRect(world.sX[s], world.sY[s], world.sX[s] + 2f, world.sY[s] + 2f, paint)
        }
        for (b in 0 until MAX_BLASTS) {
            if (!world.bAlive[b]) continue
            val a = 1f - world.bAge[b] / 0.6f
            paint.color = Color.argb((a * 200).toInt(), 255, 170, 40)
            c.drawCircle(world.bX[b], world.bY[b], 30f + world.bAge[b] * 190f, paint)
            paint.color = Color.argb((a * 220).toInt(), 255, 240, 160)
            c.drawCircle(world.bX[b], world.bY[b], 15f + world.bAge[b] * 90f, paint)
        }
    }

    private fun hpBar(c: Canvas, x: Float, y: Float, w: Float, f: Float) {
        val fr = f.coerceIn(0f, 1f)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(200, 0, 0, 0)
        c.drawRect(x - w / 2 - 1, y - 1, x + w / 2 + 1, y + 3, paint)
        paint.color = Color.rgb(((1 - fr) * 255).toInt(), (fr * 220).toInt(), 40)
        c.drawRect(x - w / 2, y, x - w / 2 + w * fr, y + 2, paint)
    }

    private fun updateText(): String? = when (updater.state) {
        UpdateState.CHECKING -> "Перевірка оновлень…"
        UpdateState.DOWNLOADING -> "Завантаження ${updater.label} v${updater.newVersion}: ${(updater.progress * 100).toInt()}%"
        UpdateState.READY -> "Оновлення v${updater.newVersion} готове. Натисни «Оновити»"
        UpdateState.UP_TO_DATE -> updater.message.ifEmpty { "Остання версія" }
        UpdateState.ERROR -> "Помилка оновлення: ${updater.message}"
        else -> null
    }

    private fun drawMenu(c: Canvas) {
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.rgb(240, 200, 80)
        paint.textSize = 90f
        c.drawText("GodHand", width / 2f, height * 0.25f, paint)
        val names = listOf("Грати", "Оновити (v${BuildConfig.VERSION_CODE})", "Вийти")
        paint.textSize = 40f
        names.forEachIndexed { i, t ->
            val top = height * 0.35f + i * 110f
            menuButtons[i].set(width / 2f - 220f, top, width / 2f + 220f, top + 90f)
            paint.color = Color.argb(220, 30, 30, 50)
            c.drawRoundRect(menuButtons[i], 20f, 20f, paint)
            paint.color = Color.WHITE
            c.drawText(t, width / 2f, top + 58f, paint)
        }
        paint.textSize = 28f
        c.drawText(updateText() ?: "", width / 2f, height * 0.35f + 3 * 110f + 40f, paint)
        drawProgress(c, height * 0.35f + 3 * 110f + 60f)
    }

    private fun drawProgress(c: Canvas, y: Float) {
        if (updater.state != UpdateState.DOWNLOADING) return
        val l = width / 2f - 250f
        paint.color = Color.argb(180, 0, 0, 0)
        c.drawRoundRect(l, y, l + 500f, y + 20f, 10f, 10f, paint)
        paint.color = Color.rgb(240, 200, 80)
        c.drawRoundRect(l, y, l + 500f * updater.progress, y + 20f, 10f, 10f, paint)
    }

    private fun drawToolbar(c: Canvas) {
        paint.style = Paint.Style.FILL
        val h = 90f
        val w = 200f
        var x = 16f
        val y = height - h - 16f
        paint.textSize = 26f
        paint.textAlign = Paint.Align.CENTER
        for (i in 0..4) {
            buttons[i].set(x, y, x + w, y + h)
            val active = i < 3 && Tool.values()[i] == tool
            paint.color = if (active) Color.rgb(240, 200, 80) else Color.argb(200, 30, 30, 40)
            c.drawRoundRect(buttons[i], 16f, 16f, paint)
            paint.color = if (active) Color.BLACK else Color.WHITE
            c.drawText(labels[i], buttons[i].centerX(), buttons[i].centerY() + 9f, paint)
            x += w + 10f
        }
        clearBtn.set(width - 196f, y, width - 16f, y + h)
        paint.color = Color.argb(200, 90, 30, 30)
        c.drawRoundRect(clearBtn, 16f, 16f, paint)
        paint.color = Color.WHITE
        c.drawText("Очистити", clearBtn.centerX(), clearBtn.centerY() + 9f, paint)
        menuBtn.set(16f, 60f, 176f, 130f)
        paint.color = Color.argb(200, 30, 30, 40)
        c.drawRoundRect(menuBtn, 16f, 16f, paint)
        paint.color = Color.WHITE
        c.drawText("Меню", menuBtn.centerX(), menuBtn.centerY() + 9f, paint)
        updateBtn.set(width - 236f, 16f, width - 16f, 86f)
        paint.color = Color.argb(200, 30, 30, 40)
        c.drawRoundRect(updateBtn, 16f, 16f, paint)
        paint.color = Color.WHITE
        paint.textSize = 28f
        c.drawText("Оновити (v${BuildConfig.VERSION_CODE})", updateBtn.centerX(), updateBtn.centerY() + 10f, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 30f
        paint.color = blue
        c.drawText("Сині: ${world.count[0]}", 20f, 40f, paint)
        paint.color = red
        c.drawText("Червоні: ${world.count[1]}", 220f, 40f, paint)
        paint.color = Color.WHITE
        c.drawText("FPS ${fps.toInt()}", 460f, 40f, paint)
        val text = updateText()
        if (text != null) {
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 26f
            c.drawText(text, width / 2f, 110f, paint)
            drawProgress(c, 124f)
        }
    }
}
