package com.godhand.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import com.godhand.android.Screen
import com.godhand.android.Updater
import com.godhand.android.content.LoadedConfig
import com.godhand.android.game.GameMap
import com.godhand.android.game.Noise
import com.godhand.android.game.TILE
import com.godhand.android.game.WorldGen
import com.godhand.android.render.Camera

/** Нова гра на карті. Крок 1b: лише земля, камера і рядок налагодження. */
class PlayScreen(
    context: Context, private val updater: Updater, private val config: LoadedConfig, private val goMenu: () -> Unit,
) : Screen {
    private val seed = System.currentTimeMillis() and 0xffffffL
    private val map: GameMap = WorldGen.generate(config.world, seed)
    private val cam = Camera(map.width * TILE.toFloat(), map.height * TILE.toFloat(), strict = true)
    private val gestures = CameraGestures(context, cam) { _, _ -> }
    private val ground: Bitmap = buildGround()
    private val dst = RectF(0f, 0f, cam.worldW, cam.worldH)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixelPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }
    private var w = 0
    private var h = 0
    private var fps = 60f
    private var sized = false

    private fun buildGround(): Bitmap {
        val px = IntArray(map.size)
        val cs = config.world.ground
        for (y in 0 until map.height) for (x in 0 until map.width) {
            val i = y * map.width + x
            val cols = cs[map.ground[i].toInt()].colors
            px[i] = cols[(Noise.hash(x, y, seed.toInt()) ushr 4) % cols.size]
        }
        return Bitmap.createBitmap(px, map.width, map.height, Bitmap.Config.ARGB_8888)
    }

    override fun resize(w: Int, h: Int) {
        this.w = w; this.h = h
        cam.setView(w, h)
        if (!sized) { cam.centerOn(cam.worldW / 2f, cam.worldH / 2f, cam.minZoom); sized = true }
    }

    override fun update(dt: Float) {
        if (dt > 0f) fps += (1f / dt - fps) * 0.05f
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
        c.drawBitmap(ground, null, dst, pixelPaint)
        c.restore()
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 26f
        paint.color = Color.WHITE
        c.drawText("seed $seed  zoom %.2f  FPS ${fps.toInt()}".format(cam.zoom), 20f, 40f, paint)
        config.warnings.firstOrNull()?.let { paint.color = Color.rgb(255, 200, 80); c.drawText(it, 20f, 160f, paint) }
        paint.color = Color.argb(200, 30, 30, 40)
        c.drawRoundRect(16f, 60f, 176f, 130f, 16f, 16f, paint)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        c.drawText("Меню", 96f, 105f, paint)
        updater.statusText()?.let { c.drawText(it, w / 2f, 110f, paint) }
    }
}
