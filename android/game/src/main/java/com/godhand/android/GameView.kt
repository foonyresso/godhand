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
import com.godhand.android.game.save.RunSnapshot
import com.godhand.android.game.save.SaveException
import com.godhand.android.game.save.SaveStore
import com.godhand.android.ui.PlayScreen
import java.io.File

/**
 * Хост: цикл кадрів, меню і перемикання екранів. Сама гра живе в екранах:
 * ArenaScreen (старий бій) і PlayScreen (нова гра на карті).
 *
 * Збереження (одне місце): партія пишеться на диск, коли застосунок іде у фон чи закривається, коли виходиш у меню
 * і раз на кілька ігрових днів. «Продовжити» читає цей файл, а якщо партія ще жива в памʼяті, повертає її.
 * Оновлення (APK чи код гри) ставляться й посеред партії: спершу зберігаємось, а після перезапуску гра сама
 * повертає в ту ж партію.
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
    private val store = SaveStore(File(context.filesDir, "saves"))
    private var menuNote: String? = null    // чому «Продовжити» не вдалось
    private var menuNoteDetail: String? = null
    private var confirmNewUntil = 0L        // «Нова гра» стирає збереження: просимо підтвердити
    private var lastSafeWall = 0L
    var crash: String? = null // текст краша з минулого запуску

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val menuRects = Array(Item.values().size) { RectF() }
    private var items: List<Item> = emptyList()

    init {
        // Оновлення ставиться, коли можна зберегтись: у меню чи посеред партії (після автозбереження). Арена не зберігається.
        updater.canInstallNow = { safeToUpdate() }
        // Щойно після оновлення: повертаємось у партію, яку лишили
        if (store.takeResume(GameContent.shellVersion, GameContent.packageVersion)) continueRun()
    }

    /** Для оболонки: чи можна зараз перезапускати гру (ставити оновлення). У партії це означає «збережено». */
    val inMenu: Boolean get() = safeToUpdate()

    private fun safeToUpdate(): Boolean {
        val s = screen ?: return true
        val run = session
        if (s !== run || run == null) return false // арена: чекаємо меню
        if (!run.hasRun) return true // ще вибирають місце аварії: нічого зберігати
        val now = System.currentTimeMillis()
        if (now - lastSafeWall > 3000L) { // не частіше, ніж раз на 3 с: це питають і щокадру
            lastSafeWall = now
            if (!run.saveNow()) return false
            store.markResume(GameContent.shellVersion, GameContent.packageVersion)
        }
        return true
    }

    fun start() {
        if (running) return
        running = true
        last = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() { running = false; session?.saveNow() }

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
        if (s == null) { session?.saveNow(); updater.tryAutoInstall() } else { s.resize(width, height); s.onShow() }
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
            Item.CONTINUE -> continueRun()
            Item.NEW -> newRun()
            Item.ARENA -> {
                val a = arena ?: ArenaScreen(context, updater) { showMenu() }.also { arena = it }
                show(a)
            }
            Item.UPDATE -> if (updater.state == UpdateState.READY) updater.requestInstall() else updater.check()
            Item.EXIT -> onExit()
        }
    }

    /** «Продовжити»: партія з памʼяті, а якщо її нема, зі збереження на диску. */
    private fun continueRun() {
        menuNote = null; menuNoteDetail = null
        val live = session
        if (live != null && live.hasRun) { show(live); return }
        val cfg = GameContent.config ?: return
        val bytes = try { store.read() } catch (e: Exception) { null }
        if (bytes == null) { menuNote = "Збереження не знайдено"; return }
        try {
            val run = RunSnapshot.restore(bytes, cfg.world, cfg.people, cfg.buildings)
            val p = PlayScreen.resume(context, updater, cfg, store, run, { showMenu() }, { newRunNow() })
            session = p
            show(p)
        } catch (e: SaveException) {
            menuNote = e.userText; menuNoteDetail = e.message
        } catch (e: OutOfMemoryError) {
            menuNote = "Не вистачає памʼяті, щоб відкрити збереження"
        } catch (e: Exception) {
            menuNote = "Збереження не відкрилось"; menuNoteDetail = e.javaClass.simpleName
        }
    }

    /** «Нова гра»: якщо є збереження, перший тап просить підтвердження, другий (протягом 4 с) починає нову. */
    private fun newRun() {
        val cfg = GameContent.config ?: return
        val now = System.currentTimeMillis()
        if ((session?.hasRun == true || store.exists()) && now > confirmNewUntil) { confirmNewUntil = now + 4000L; return }
        newRunNow()
    }

    /** Starts a new run without asking (the end-of-game screen: the old run is over). */
    private fun newRunNow() {
        val cfg = GameContent.config ?: return
        confirmNewUntil = 0L; menuNote = null; menuNoteDetail = null
        val p = PlayScreen.newGame(context, updater, cfg, store, { showMenu() }, { newRunNow() })
        session = p
        show(p)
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
        items = Item.values().filter { it != Item.CONTINUE || session?.hasRun == true || store.exists() }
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
            val confirming = item == Item.NEW && System.currentTimeMillis() < confirmNewUntil
            val label = if (item == Item.UPDATE) "Оновити (v${GameContent.shellVersion})" else if (confirming) "Стерти збереження? Ще раз" else item.label
            c.drawText(label, width / 2f, top + 56f, paint)
        }
        val below = height * 0.28f + items.size * 100f
        paint.textSize = 28f
        c.drawText(updater.statusText() ?: "", width / 2f, below + 30f, paint)
        menuNote?.let {
            paint.color = Color.rgb(255, 130, 120)
            c.drawText(it, width / 2f, below + 150f, paint)
            menuNoteDetail?.let { d -> paint.textSize = 22f; c.drawText(d.take(70), width / 2f, below + 182f, paint); paint.textSize = 28f }
            paint.color = Color.WHITE
        }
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
