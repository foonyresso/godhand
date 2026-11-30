package com.godhand.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import com.godhand.android.Screen
import com.godhand.android.api.UpdateApi
import com.godhand.android.api.UpdateState
import com.godhand.android.content.LoadedConfig
import com.godhand.android.game.GameMap
import com.godhand.android.game.GameSim
import com.godhand.android.game.Landing
import com.godhand.android.game.SimClock
import com.godhand.android.game.TILE
import com.godhand.android.game.WorldGen
import com.godhand.android.render.Camera
import com.godhand.android.render.FrameStats
import com.godhand.android.render.MapRenderer
import com.godhand.android.render.WorldView

private const val METEOR_RADIUS = 8

/** Нова гра: вибір місця аварії, потім сама симуляція. */
class PlayScreen(
    context: Context, private val updater: UpdateApi, private val config: LoadedConfig, private val goMenu: () -> Unit,
) : Screen {
    private val seed = System.currentTimeMillis() and 0xffffffL
    private val map: GameMap = WorldGen.generate(config.world, seed)
    private val cam = Camera(map.width * TILE.toFloat(), map.height * TILE.toFloat(), strict = true)
    private val renderer = MapRenderer(map, config.art)
    private val stats = FrameStats()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hud = Hud()
    private val stockWin = StockWindow()
    private val card = PersonCard()
    private val clock = SimClock()
    private var gcStart = gcCount()
    private var gcStamp = System.nanoTime()
    private var w = 0
    private var h = 0
    private var fps = 60f
    private var sized = false

    // choosing the crash site
    private var sim: GameSim? = null
    private var worldView: WorldView? = null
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

    private fun gcCount(): Long = try { android.os.Debug.getRuntimeStat("art.gc.gc-count").toLong() } catch (e: Exception) { 0L }

    override fun resize(w: Int, h: Int) {
        this.w = w; this.h = h
        cam.setView(w, h)
        hud.layout(w, h)
        stockWin.layout(w, h)
        card.layout(w, h)
        randomBtn.set(16f, h - 96f, 456f, h - 16f)
        confirmBtn.set(w - 456f, h - 96f, w - 16f, h - 16f)
        if (!sized) { cam.centerOn(cam.worldW / 2f, cam.worldH / 2f, cam.minZoom); sized = true }
    }

    override fun update(dt: Float) {
        if (dt > 0f) { fps += (1f / dt - fps) * 0.05f; stats.add(dt * 1000f) }
        fxT += dt
        shakeT += dt
        for (k in 0 until 8) if (meteorAge[k] < 20f) meteorAge[k] += dt
        val s = sim ?: return
        clock.advance(dt) { s.step(it) }
        drainDirty()
        hud.tick(dt)
        for (e in s.events) hud.showToast(when (e) {
            GameSim.EV_CAMPFIRE_LIT -> "Вогнище горить"
            GameSim.EV_HUT_READY -> "Перший притулок готовий"
            else -> "Етап 1 завершено"
        })
        s.events.clear()
        // a skill went up a level: a short toast (the last one wins when several come in a frame)
        if (s.levelUps.isNotEmpty()) {
            val e = s.levelUps[s.levelUps.size - 1]
            hud.showToast("${s.nameOf(e shr 16)}: ${s.pcfg.skills.list[(e shr 8) and 0xFF].name}, рівень ${e and 0xFF}")
            s.levelUps.clear()
        }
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
                if (sp >= 0) { clock.speed = sp; return }
                if (hud.hitMeteor(e.x, e.y)) { hud.meteorArmed = !hud.meteorArmed; return }
                if (hud.hitStress(e.x, e.y)) {
                    sim?.spawnDummies(1000, (cam.x / TILE).toInt(), (cam.y / TILE).toInt()); return
                }
                if (hud.hitClearStress(e.x, e.y)) { sim?.clearDummies(); return }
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
                return
            }
            val tx = (cam.toWorldX(sx) / TILE).toInt()
            val ty = (cam.toWorldY(sy) / TILE).toInt()
            if (!map.inside(tx, ty)) return
            s.destroyArea(tx, ty, METEOR_RADIUS)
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
        worldView = WorldView(s, renderer.atlas)
        renderer.invalidateAll()
        drainDirty()
        fxT = 0f
        cam.centerOn(markX * TILE.toFloat(), markY * TILE.toFloat(), 2f)
    }

    private fun reasonText(r: String): String = when (r) {
        Landing.R_WATER -> "Тут вода"
        Landing.R_MOUNTAIN -> "Тут гори"
        Landing.R_BORDER -> "Надто близько до краю карти"
        Landing.R_ROUGH -> "Земля нерівна: потрібна суха ділянка"
        Landing.R_TREES -> "Замало дерев поблизу"
        Landing.R_BOULDERS -> "Замало каменів поблизу"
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
            drawSelection(c, wv)
            drawMeteors(c)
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

    private fun drawSelection(c: Canvas, wv: WorldView) {
        val i = card.selected
        val s = sim ?: return
        if (i < 0 || i >= s.realCount) return
        card.drawMarker(c, paint, s, wv.personX(i), wv.personY(i))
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
        sim?.let { hud.drawTools(c, paint, it.dummyCount) }
        sim?.let { hud.drawCounters(c, paint, it); hud.drawGoals(c, paint, it, w); card.draw(c, paint, it); if (stockWin.open) stockWin.draw(c, paint, it, w, h) }
        if (sim == null) drawChooser(c)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 24f
        paint.color = Color.WHITE
        updater.statusText()?.let { c.drawText(it, w / 2f, 120f, paint) }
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
