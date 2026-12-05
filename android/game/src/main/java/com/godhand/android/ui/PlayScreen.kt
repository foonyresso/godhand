package com.godhand.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import com.godhand.android.Screen
import com.godhand.android.api.UpdateApi
import com.godhand.android.api.UpdateState
import com.godhand.android.content.LoadedConfig
import com.godhand.android.game.B_DONE
import com.godhand.android.game.DayLight
import com.godhand.android.game.GameMap
import com.godhand.android.game.GameSim
import com.godhand.android.game.Landing
import com.godhand.android.game.SimClock
import com.godhand.android.game.TILE
import com.godhand.android.game.WorldGen
import com.godhand.android.game.save.RestoredRun
import com.godhand.android.game.save.RunSnapshot
import com.godhand.android.game.save.SaveStore
import com.godhand.android.game.save.ViewState
import com.godhand.android.render.Camera
import com.godhand.android.render.FrameStats
import com.godhand.android.render.Highlight
import com.godhand.android.render.MapRenderer
import com.godhand.android.render.WorldView

private const val METEOR_RADIUS = 8
private const val MORNING_HOUR = 6.0

private const val GLOW_RADIUS = 7f * TILE

/**
 * Партія: вибір місця аварії, потім сама симуляція. Нова партія ([newGame]) або продовження зі збереження ([resume]).
 * Збереження: коли закрили застосунок чи вийшли в меню ([saveNow]) і раз на кілька ігрових днів у фоні.
 */
class PlayScreen private constructor(
    context: Context, private val updater: UpdateApi, private val config: LoadedConfig, private val store: SaveStore,
    private val map: GameMap, restored: RestoredRun?, private val goMenu: () -> Unit, private val startNew: () -> Unit = goMenu,
) : Screen {
    companion object {
        fun newGame(context: Context, updater: UpdateApi, config: LoadedConfig, store: SaveStore, goMenu: () -> Unit, startNew: () -> Unit = goMenu): PlayScreen {
            val map = WorldGen.generate(config.world, System.currentTimeMillis() and 0xffffffL)
            return PlayScreen(context, updater, config, store, map, null, goMenu, startNew)
        }

        fun resume(context: Context, updater: UpdateApi, config: LoadedConfig, store: SaveStore, run: RestoredRun, goMenu: () -> Unit, startNew: () -> Unit = goMenu) =
            PlayScreen(context, updater, config, store, run.sim.map, run, goMenu, startNew)
    }

    private val seed = map.seed
    private val cam = Camera(map.width * TILE.toFloat(), map.height * TILE.toFloat(), strict = true)
    private val renderer = MapRenderer(map, config.art)
    private val stats = FrameStats()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hud = Hud()
    private val stockWin = StockWindow()
    private val card = PersonCard()
    private val highlight = Highlight().also { renderer.highlight = it }
    private val clock = SimClock()
    private var gcStart = gcCount()
    private var gcStamp = System.nanoTime()
    private var w = 0
    private var h = 0
    private var fps = 60f
    private var sized = false

    // choosing the crash site
    private var sim: GameSim? = restored?.sim
    private var worldView: WorldView? = restored?.sim?.let { WorldView(it, renderer.atlas, highlight) }
    private var pendingView: ViewState? = restored?.view
    private var markX = -1
    private var markY = -1
    private var markReason: String? = null // null = ok
    private var randomPresses = 0
    private val randomBtn = RectF()
    private val confirmBtn = RectF()

    // arrival and meteor effects (real time)
    private var fxT = 99f
    private var shakeT = 99f
    private val meteorX = FloatArray(8)
    private val meteorY = FloatArray(8)
    private val meteorAge = FloatArray(8) { 99f }
    private var meteorNext = 0

    private val gestures = CameraGestures(context, cam) { x, y -> onTap(x, y) }

    // saving
    private var stepCount = 0L        // sim steps made here; a save is needed when it moved since the last one
    @Volatile private var savedAtStep = 0L
    private var lastAutosaveDay = restored?.sim?.day ?: 1
    @Volatile private var asyncBusy = false
    @Volatile private var saveFailed = false
    private var overSaved = false
    private val newGameBtn = RectF()
    private val menuBtn = RectF()
    private var skipTarget = -1.0     // debug: run fast to this world time

    // night light: the whole frame is multiplied by the tint, fires glow additively
    private val glowPaint = Paint().apply {
        shader = RadialGradient(0f, 0f, 1f, intArrayOf(Color.argb(210, 255, 170, 70), Color.argb(100, 255, 120, 40), Color.argb(0, 255, 90, 20)),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }

    private fun gcCount(): Long = try { android.os.Debug.getRuntimeStat("art.gc.gc-count").toLong() } catch (e: Exception) { 0L }

    override fun resize(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        this.w = w; this.h = h
        cam.setView(w, h)
        hud.layout(w, h)
        stockWin.layout(w, h)
        card.layout(w, h)
        newGameBtn.set(w / 2f - 330f, h / 2f + 60f, w / 2f - 10f, h / 2f + 140f)
        menuBtn.set(w / 2f + 10f, h / 2f + 60f, w / 2f + 330f, h / 2f + 140f)
        randomBtn.set(16f, h - 96f, 456f, h - 16f)
        confirmBtn.set(w - 456f, h - 96f, w - 16f, h - 16f)
        if (!sized) {
            val v = pendingView
            if (v != null) cam.centerOn(v.camX, v.camY, v.zoom) else cam.centerOn(cam.worldW / 2f, cam.worldH / 2f, cam.minZoom)
            pendingView = null
            sized = true
        }
    }

    override fun update(dt: Float) {
        if (dt > 0f) { fps += (1f / dt - fps) * 0.05f; stats.add(dt * 1000f) }
        fxT += dt
        highlight.update(dt)
        syncHighlight()
        shakeT += dt
        for (k in 0 until 8) if (meteorAge[k] < 20f) meteorAge[k] += dt
        val s = sim ?: return
        if (s.gameOver) skipTarget = -1.0
        else if (skipTarget >= 0.0) skipFast(s) else clock.advance(dt) { s.step(it); stepCount++ }
        drainDirty()
        if (s.day - lastAutosaveDay >= s.world.calendar.autosaveDays) { lastAutosaveDay = s.day; autosaveAsync() }
        hud.tick(dt)
        for (e in s.events) hud.showToast(when (e and 0xFF) {
            GameSim.EV_CAMPFIRE_LIT -> "Вогнище горить"
            GameSim.EV_HUT_READY -> "Перший притулок готовий"
            GameSim.EV_HUNGRY -> "Запаси їжі закінчились. Шукайте ягоди"
            GameSim.EV_STARVING -> "${s.nameOf(e shr 8)} помирає з голоду"
            GameSim.EV_BORN -> "Народилась дитина: ${s.nameOf(e shr 8)}"
            GameSim.EV_SHED_READY -> "Склад збудовано: місця більше"
            GameSim.EV_HOUSE_READY -> "Ще одна хатина готова"
            GameSim.EV_DIED -> "${s.nameOf(e shr 8)} помер"
            GameSim.EV_GAME_OVER -> "Усі загинули"
            GameSim.EV_GOAL_SURVIVED -> "Ви вижили ${s.pcfg.needs.goalDays} днів!"
            else -> "Етап 1 завершено"
        })
        s.events.clear()
        if (s.gameOver && !overSaved) { overSaved = true; saveNow(force = true) }
        // a skill went up a level: a short toast (the last one wins when several come in a frame)
        if (s.levelUps.isNotEmpty()) {
            val e = s.levelUps[s.levelUps.size - 1]
            hud.showToast("${s.nameOf(e shr 16)}: ${s.pcfg.skills.list[(e shr 8) and 0xFF].name}, рівень ${e and 0xFF}")
            s.levelUps.clear()
        }
    }

    /** Debug: run the sim as fast as a frame allows until the world clock reaches the target. */
    private fun skipFast(s: GameSim) {
        val t0 = System.nanoTime()
        do { s.step(clock.step); stepCount++ } while (s.worldSeconds < skipTarget && System.nanoTime() - t0 < 12_000_000L)
        if (s.worldSeconds >= skipTarget) skipTarget = -1.0
    }

    private fun setSpeed(sp: Int) {
        clock.speed = sp
        clock.maxSteps = if (sp > 5) 80 else 8
        clock.budgetNanos = if (sp > 5) 14_000_000L else 0L
    }

    // ======================= saving =======================

    /** There is a run in progress (not just the crash-site chooser). */
    val hasRun: Boolean get() = sim != null

    /** Where the camera looks, saved with the run. */
    private fun viewState() = ViewState(cam.x, cam.y, cam.zoom)

    /** Saves now, on this thread (exit, background, menu, before an update). Does nothing when nothing changed. Returns false if writing failed. */
    fun saveNow(force: Boolean = false): Boolean {
        val s = sim ?: return true
        if (!force && stepCount == savedAtStep && !saveFailed) return true
        return try {
            val snap = RunSnapshot.take(s, viewState())
            store.write(snap.seq, snap.encode())
            savedAtStep = stepCount; saveFailed = false
            true
        } catch (e: Exception) {
            saveFailed = true
            false
        }
    }

    /** Background save: the state is copied here, between two sim steps; packing and writing happen on a worker thread. */
    private fun autosaveAsync() {
        val s = sim ?: return
        if (asyncBusy) return
        val snap = try { RunSnapshot.take(s, viewState()) } catch (e: Exception) { return }
        val at = stepCount
        asyncBusy = true
        Thread {
            try { store.write(snap.seq, snap.encode()); if (at > savedAtStep) savedAtStep = at; saveFailed = false } catch (e: Exception) { saveFailed = true }
            asyncBusy = false
        }.start()
    }

    private fun drainDirty() {
        if (map.dirtyOverflow) { renderer.refreshOverview(); map.dirtyOverflow = false; map.dirtyCount = 0; return }
        for (k in 0 until map.dirtyCount) { val i = map.dirty[k]; renderer.refreshOverviewPixel(i % map.width, i / map.width) }
        map.dirtyCount = 0
    }

    // ======================= input =======================

    private var windowTouch = false // the touch started in the stock window or the person card

    override fun onTouch(e: MotionEvent) {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) windowTouch = stockWin.open || card.hit(e.x, e.y)
        if (sim?.gameOver == true) {
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                if (newGameBtn.contains(e.x, e.y)) { store.delete(); startNew() }
                else if (menuBtn.contains(e.x, e.y)) goMenu()
            }
            return
        }
        if (windowTouch) {
            if (stockWin.open) stockWin.onTouch(e) else card.onTouch(e)
            if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) windowTouch = false
            return
        }
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            if (hud.hitMenu(e.x, e.y)) { goMenu(); return }
            if (sim != null) {
                if (hud.hitStock(e.x, e.y)) { stockWin.open = true; return }
                val sp = hud.hitSpeed(e.x, e.y)
                if (sp >= 0) { setSpeed(sp); return }
                if (hud.hitMeteor(e.x, e.y)) { hud.meteorArmed = !hud.meteorArmed; return }
                if (hud.hitStress(e.x, e.y)) {
                    sim?.spawnDummies(1000, (cam.x / TILE).toInt(), (cam.y / TILE).toInt()); return
                }
                if (hud.hitClearStress(e.x, e.y)) { sim?.clearDummies(); return }
                when (hud.hitDebug(e.x, e.y)) {
                    Hud.DBG_X20 -> { setSpeed(20); return }
                    Hud.DBG_X50 -> { setSpeed(50); return }
                    Hud.DBG_MORNING -> { sim?.let { skipTarget = it.calendar.nextTimeOfDay(it.worldSeconds, MORNING_HOUR) }; return }
                }
            } else {
                if (randomBtn.contains(e.x, e.y)) { randomSpot(); return }
                if (confirmBtn.contains(e.x, e.y)) { confirm(); return }
            }
        }
        gestures.onTouch(e)
    }

    private fun onTap(sx: Float, sy: Float) {
        val s = sim
        if (s != null) {
            if (!hud.meteorArmed) {
                val p = card.pick(s, cam, sx, sy)
                if (p >= 0) card.select(p) else card.close()
                syncHighlight()
                return
            }
            val tx = (cam.toWorldX(sx) / TILE).toInt()
            val ty = (cam.toWorldY(sy) / TILE).toInt()
            if (!map.inside(tx, ty)) return
            s.destroyArea(tx, ty, METEOR_RADIUS)
            stepCount++
            meteorX[meteorNext] = (tx + 0.5f) * TILE; meteorY[meteorNext] = (ty + 0.5f) * TILE
            meteorAge[meteorNext] = 0f; meteorNext = (meteorNext + 1) % 8
            shakeT = 0f
            hud.meteorArmed = false
            return
        }
        val tx = (cam.toWorldX(sx) / TILE).toInt()
        val ty = (cam.toWorldY(sy) / TILE).toInt()
        if (!map.inside(tx, ty)) return
        mark(tx, ty)
    }

    private fun mark(tx: Int, ty: Int) {
        markX = tx; markY = ty
        markReason = Landing.check(map, tx, ty, config.world.landing)
    }

    private fun randomSpot() {
        var i = WorldGen.randomLanding(map, randomPresses++)
        if (i < 0) i = map.landingY * map.width + map.landingX
        mark(i % map.width, i / map.width)
        cam.centerOn(markX * TILE + TILE / 2f, markY * TILE + TILE / 2f, maxOf(cam.zoom, 1f))
    }

    private fun confirm() {
        if (markX < 0 || markReason != null) return
        Landing.applyCrash(map, markX, markY)
        val s = GameSim(map, config.world, config.people, config.buildings)
        s.crashAt(markX - 1, markY - 1)
        sim = s
        lastAutosaveDay = s.day
        worldView = WorldView(s, renderer.atlas, highlight)
        renderer.invalidateAll()
        drainDirty()
        fxT = 0f
        cam.centerOn(markX * TILE.toFloat(), markY * TILE.toFloat(), 2f)
        saveNow(force = true) // the first save of a new run replaces the old one
    }

    private fun reasonText(r: String): String = when (r) {
        Landing.R_WATER -> "Тут вода"
        Landing.R_MOUNTAIN -> "Тут гори"
        Landing.R_BORDER -> "Надто близько до краю карти"
        Landing.R_ROUGH -> "Земля нерівна: потрібна суха ділянка"
        Landing.R_TREES -> "Замало дерев поблизу"
        Landing.R_BOULDERS -> "Замало каменів поблизу"
        Landing.R_BUSHES -> "Немає ягідних кущів поблизу: буде голод"
        Landing.R_ENCLOSED -> "Місце затиснуте, нікуди йти"
        else -> r
    }

    // ======================= draw =======================

    override fun draw(c: Canvas) {
        c.drawColor(Color.rgb(20, 40, 70))
        val sh = minOf(fxT, shakeT)
        val shake = if (sh < 0.6f) (1f - sh / 0.6f) * 10f else 0f
        c.save()
        c.translate(w / 2f + (Math.sin(fxT * 90.0).toFloat()) * shake, h / 2f + (Math.cos(fxT * 77.0).toFloat()) * shake)
        c.scale(cam.zoom, cam.zoom)
        c.translate(-cam.x, -cam.y)
        renderer.draw(c, cam)
        val wv = worldView
        if (wv != null) {
            wv.prepare(cam, clock.alpha)
            if (renderer.overviewMode) wv.drawDots(c, cam)
            renderer.drawObjects(c, cam, wv)
            drawSmoke(c)
            drawMeteors(c)
            drawLight(c)
        } else {
            renderer.drawObjects(c, cam)
            drawMark(c)
        }
        c.restore()
        drawHud(c)
    }

    private fun drawMark(c: Canvas) {
        if (markX < 0) return
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f / cam.zoom.coerceAtMost(1f)
        paint.color = if (markReason == null) Color.rgb(80, 230, 100) else Color.rgb(240, 70, 70)
        val cx = (markX + 0.5f) * TILE; val cy = (markY + 0.5f) * TILE
        c.drawCircle(cx, cy, 4f * TILE, paint)
        c.drawLine(cx - 24f, cy, cx + 24f, cy, paint)
        c.drawLine(cx, cy - 24f, cx, cy + 24f, paint)
    }

    /** Day and night: one multiply over the frame (nothing by day) and a warm glow around finished campfires at night. */
    private fun drawLight(c: Canvas) {
        val s = sim ?: return
        val tint = DayLight.tint(s.world.calendar, s.calendar.hour(s.worldSeconds))
        if (tint != -1) c.drawColor(tint, PorterDuff.Mode.MULTIPLY)
        val glow = DayLight.glow(tint)
        if (glow <= 0f) return
        val b = s.buildings
        val campfire = s.bcfg.index("campfire")
        for (i in 0 until b.count) {
            if (!b.alive[i] || b.type[i] != campfire || b.state[i].toInt() != B_DONE) continue
            val flicker = 0.88f + 0.12f * Math.sin(s.time * 9.0 + i * 1.7).toFloat() * Math.sin(s.time * 5.3).toFloat()
            glowPaint.alpha = (255 * glow * flicker).toInt().coerceIn(0, 255)
            c.save()
            c.translate((b.tx[i] + b.w[i] / 2f) * TILE, (b.ty[i] + b.h[i] / 2f) * TILE)
            c.scale(GLOW_RADIUS, GLOW_RADIUS)
            c.drawCircle(0f, 0f, 1f, glowPaint)
            c.restore()
        }
    }

    /** Keeps the glow on the person whose card is open (card X also drops the glow). */
    private fun syncHighlight() {
        val i = card.selected
        if (i >= 0) highlight.select(Highlight.KIND_PERSON, i) else highlight.clear()
    }

    private fun drawMeteors(c: Canvas) {
        paint.style = Paint.Style.FILL
        for (k in 0 until 8) {
            val a = meteorAge[k]
            if (a >= 12f) continue
            val rMax = METEOR_RADIUS * TILE.toFloat()
            if (a < 0.7f) {
                val f = a / 0.7f
                paint.color = Color.argb(((1f - f) * 210).toInt(), 255, 150, 40)
                c.drawCircle(meteorX[k], meteorY[k], rMax * (0.3f + 0.7f * f), paint)
                paint.color = Color.argb(((1f - f) * 230).toInt(), 255, 240, 170)
                c.drawCircle(meteorX[k], meteorY[k], rMax * 0.5f * (0.3f + 0.7f * f), paint)
            }
            // a scorch mark that fades away
            paint.color = Color.argb(((1f - a / 12f) * 90).toInt(), 20, 14, 10)
            c.drawCircle(meteorX[k], meteorY[k], rMax * 0.75f, paint)
        }
    }

    private fun drawSmoke(c: Canvas) {
        if (fxT > 4f) return
        paint.style = Paint.Style.FILL
        for (k in 0 until 6) {
            val t = fxT - k * 0.25f
            if (t < 0f) continue
            val a = (1f - t / 3.5f).coerceIn(0f, 1f)
            paint.color = Color.argb((a * 150).toInt(), 90, 90, 95)
            c.drawCircle(markX * TILE + (k - 3) * 9f + Math.sin(t * 2.0).toFloat() * 6f, markY * TILE - t * 22f, 10f + t * 6f, paint)
        }
    }

    private fun drawHud(c: Canvas) {
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 24f
        paint.color = Color.WHITE
        val minutes = (System.nanoTime() - gcStamp) / 6e10
        val gcPerMin = if (minutes > 0.05) (gcCount() - gcStart) / minutes else 0.0
        val heapMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576
        c.drawText(
            "seed $seed  x%.2f  FPS ${fps.toInt()}  p95 %.1f мс  GC %.1f/хв  чанки ${renderer.cachedChunks}/24 %s  купа $heapMb МБ  рейс %.1f с"
                .format(cam.zoom, stats.p95(), gcPerMin, if (renderer.overviewMode) "огляд" else "тайли", sim?.averageTripSeconds() ?: 0f), 20f, 36f, paint)
        config.warnings.firstOrNull()?.let { paint.color = Color.rgb(255, 200, 80); c.drawText(it, 20f, 170f, paint) }
        hud.draw(c, paint, clock.speed)
        sim?.let { hud.drawTools(c, paint, it.dummyCount, clock.speed, skipTarget >= 0.0) }
        sim?.let { hud.drawCounters(c, paint, it); hud.drawClock(c, paint, it); hud.drawPeople(c, paint, it); hud.drawPlan(c, paint, it); hud.drawGoals(c, paint, it, w); if (it.gameOver) drawGameOver(c, it); card.draw(c, paint, it); if (stockWin.open) stockWin.draw(c, paint, it, w, h) }
        if (sim == null) drawChooser(c)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 24f
        paint.color = Color.WHITE
        updater.statusText()?.let { c.drawText(it, w / 2f, 120f, paint) }
    }

    private fun drawGameOver(c: Canvas, s: GameSim) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(170, 0, 0, 0)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        UiStyle.panel(c, paint, w / 2f - 380f, h / 2f - 200f, w / 2f + 380f, h / 2f + 170f)
        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.rgb(255, 120, 110)
        paint.textSize = 52f
        c.drawText("Гра закінчилась", w / 2f, h / 2f - 130f, paint)
        paint.color = Color.WHITE
        paint.textSize = 32f
        c.drawText("Ви протрималися днів: ${s.overDay}", w / 2f, h / 2f - 60f, paint)
        c.drawText("Збудовано споруд: ${s.builtCount()}", w / 2f, h / 2f - 10f, paint)
        c.drawText("З'їдено порцій їжі: ${s.eaten}", w / 2f, h / 2f + 40f, paint)
        UiStyle.button(c, paint, newGameBtn, "Нова гра", size = 32f)
        UiStyle.button(c, paint, menuBtn, "Меню", size = 32f)
    }

    private fun drawChooser(c: Canvas) {
        paint.textAlign = Paint.Align.CENTER
        UiStyle.panel(c, paint, w / 2f - 380f, 150f, w / 2f + 380f, 270f)
        paint.color = Color.WHITE
        paint.textSize = 36f
        c.drawText("Оберіть місце аварії", w / 2f, 200f, paint)
        paint.textSize = 28f
        val r = markReason
        if (markX < 0) c.drawText("Торкніться карти або натисніть «Випадкове місце»", w / 2f, 245f, paint)
        else if (r == null) { paint.color = Color.rgb(120, 240, 130); c.drawText("Гарне місце. Можна приземлятись", w / 2f, 245f, paint) }
        else { paint.color = Color.rgb(255, 110, 110); c.drawText(reasonText(r), w / 2f, 245f, paint) }
        UiStyle.button(c, paint, randomBtn, "Випадкове добре місце", size = 30f)
        UiStyle.button(c, paint, confirmBtn, "Приземлитись", enabled = markX >= 0 && markReason == null, size = 30f)
    }
}
