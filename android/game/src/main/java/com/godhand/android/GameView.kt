package com.godhand.android

import com.godhand.android.api.UpdateApi
import com.godhand.android.api.UpdateState
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import com.godhand.android.ui.PlayScreen

/**
 * Хост: цикл кадрів, меню і перемикання екранів. Сама гра живе в екранах:
 * ArenaScreen (старий бій) і PlayScreen (нова гра на карті).
 */
class GameView(context: Context, private val updater: UpdateApi, private val onExit: () -> Unit) :
    View(context), Choreographer.FrameCallback {

    private enum class Item(val label: String) {
        CONTINUE("Продовжити"), NEW("Нова гра"), ARENA("Арена"), UPDATE("Оновити"), EXIT("Вийти")
    }

    private var last = 0L
    private var running = false
    private var screen: Screen? = null // null = меню
    private var arena: ArenaScreen? = null
    private var session: PlayScreen? = null // партія, що живе в памʼяті, доки процес не вбито
    var crash: String? = null // текст краша з минулого запуску

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val menuRects = Array(Item.values().size) { RectF() }
    private var items: List<Item> = emptyList()

    init {
        // Оновлення не ставиться посеред партії: лише коли відкрите меню
        updater.canInstallNow = { screen == null }
    }

    val inMenu: Boolean get() = screen == null

    fun start() {
        if (running) return
        running = true
        last = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() { running = false }

    override fun doFrame(nanos: Long) {
        if (!running) return
        if (last != 0L) screen?.update(((nanos - last) / 1e9f))
        last = nanos
        invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        arena?.resize(w, h)
        session?.resize(w, h)
    }

    private fun show(s: Screen?) {
        screen = s
        if (s == null) updater.tryAutoInstall() else { s.resize(width, height); s.onShow() }
    }

    fun showMenu() = show(null)

    fun onBack(): Boolean {
        val s = screen ?: return false
        if (!s.onBack()) showMenu()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (crash != null) {
            if (e.actionMasked == MotionEvent.ACTION_UP) crash = null
            return true
        }
        val s = screen
        if (s == null) {
            if (e.actionMasked == MotionEvent.ACTION_UP) menuTap(e.x, e.y)
        } else s.onTouch(e)
        return true
    }

    private fun menuTap(sx: Float, sy: Float) {
        val i = items.indices.firstOrNull { menuRects[it].contains(sx, sy) } ?: return
        when (items[i]) {
            Item.CONTINUE -> session?.let { show(it) }
            Item.NEW -> GameContent.config?.let { cfg -> val p = PlayScreen(context, updater, cfg) { showMenu() }; session = p; show(p) }
            Item.ARENA -> {
                val a = arena ?: ArenaScreen(context, updater) { showMenu() }.also { arena = it }
                show(a)
            }
            Item.UPDATE -> if (updater.state == UpdateState.READY) updater.requestInstall() else updater.check()
            Item.EXIT -> onExit()
        }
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
        val s = screen
        if (s == null) drawMenu(c) else s.draw(c)
    }

    private fun drawMenu(c: Canvas) {
        items = Item.values().filter { it != Item.CONTINUE || session != null }
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.rgb(240, 200, 80)
        paint.textSize = 90f
        c.drawText("GodHand", width / 2f, height * 0.2f, paint)
        paint.textSize = 40f
        items.forEachIndexed { i, item ->
            val top = height * 0.28f + i * 100f
            menuRects[i].set(width / 2f - 220f, top, width / 2f + 220f, top + 84f)
            paint.color = Color.argb(220, 30, 30, 50)
            c.drawRoundRect(menuRects[i], 20f, 20f, paint)
            paint.color = Color.WHITE
            val label = if (item == Item.UPDATE) "Оновити (v${GameContent.shellVersion})" else item.label
            c.drawText(label, width / 2f, top + 56f, paint)
        }
        val below = height * 0.28f + items.size * 100f
        paint.textSize = 28f
        c.drawText(updater.statusText() ?: "", width / 2f, below + 30f, paint)
        if (updater.state == UpdateState.DOWNLOADING) {
            val l = width / 2f - 250f
            val y = below + 50f
            paint.color = Color.argb(180, 0, 0, 0)
            c.drawRoundRect(l, y, l + 500f, y + 20f, 10f, 10f, paint)
            paint.color = Color.rgb(240, 200, 80)
            c.drawRoundRect(l, y, l + 500f * updater.progress, y + 20f, 10f, 10f, paint)
        }
    }
}
