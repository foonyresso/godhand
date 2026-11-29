package com.godhand.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import com.godhand.android.Screen
import com.godhand.android.Updater
import com.godhand.android.content.LoadedConfig
import com.godhand.android.game.GameMap
import com.godhand.android.game.TILE
import com.godhand.android.game.WorldGen
import com.godhand.android.render.Camera
import com.godhand.android.render.FrameStats
import com.godhand.android.render.MapRenderer

/** Нова гра на карті. Крок 1b: лише земля, камера і рядок налагодження. */
class PlayScreen(
    context: Context, private val updater: Updater, private val config: LoadedConfig, private val goMenu: () -> Unit,
) : Screen {
    private val seed = System.currentTimeMillis() and 0xffffffL
    private val map: GameMap = WorldGen.generate(config.world, seed)
    private val cam = Camera(map.width * TILE.toFloat(), map.height * TILE.toFloat(), strict = true)
    private val gestures = CameraGestures(context, cam) { _, _ -> }
    private val renderer = MapRenderer(map, config.art)
    private val stats = FrameStats()
    private var gcStart = gcCount()
    private var gcStamp = System.nanoTime()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixelPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }
    private var w = 0
    private var h = 0
    private var fps = 60f
    private var sized = false

    private fun gcCount(): Long = try { android.os.Debug.getRuntimeStat("art.gc.gc-count").toLong() } catch (e: Exception) { 0L }

    override fun resize(w: Int, h: Int) {
        this.w = w; this.h = h
        cam.setView(w, h)
        if (!sized) { cam.centerOn(cam.worldW / 2f, cam.worldH / 2f, cam.minZoom); sized = true }
    }

    override fun update(dt: Float) {
        if (dt > 0f) { fps += (1f / dt - fps) * 0.05f; stats.add(dt * 1000f) }
    }

    override fun onTouch(e: MotionEvent) {
        if (e.actionMasked == MotionEvent.ACTION_UP && e.x < 200f && e.y > 60f && e.y < 130f) { goMenu(); return }
        gestures.onTouch(e)
    }

    override fun draw(c: Canvas) {
        c.drawColor(Color.rgb(20, 40, 70))
        c.save()
        c.translate(w / 2f, h / 2f)
        c.scale(cam.zoom, cam.zoom)
        c.translate(-cam.x, -cam.y)
        renderer.draw(c, cam)
        renderer.drawObjects(c, cam)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f / cam.zoom
        paint.color = Color.GREEN
        c.drawCircle((map.landingX + 0.5f) * TILE, (map.landingY + 0.5f) * TILE, 3f * TILE, paint) // temporary: default landing
        c.restore()
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 26f
        paint.color = Color.WHITE
        val minutes = (System.nanoTime() - gcStamp) / 6e10
        val gcPerMin = if (minutes > 0.05) (gcCount() - gcStart) / minutes else 0.0
        val heapMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576
        c.drawText(
            "seed $seed  zoom %.2f  FPS ${fps.toInt()}  p95 %.1f ms  GC %.1f/min  chunks ${renderer.cachedChunks}/24 %s  heap $heapMb MB"
                .format(cam.zoom, stats.p95(), gcPerMin, if (renderer.overviewMode) "overview" else "tiles"), 20f, 40f, paint)
        config.warnings.firstOrNull()?.let { paint.color = Color.rgb(255, 200, 80); c.drawText(it, 20f, 160f, paint) }
        paint.color = Color.argb(200, 30, 30, 40)
        c.drawRoundRect(16f, 60f, 176f, 130f, 16f, 16f, paint)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        c.drawText("Меню", 96f, 105f, paint)
        updater.statusText()?.let { c.drawText(it, w / 2f, 110f, paint) }
    }
}
