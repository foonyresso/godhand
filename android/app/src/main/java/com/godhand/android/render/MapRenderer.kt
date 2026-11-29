package com.godhand.android.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Rect
import com.godhand.android.content.ArtConfig
import com.godhand.android.game.CHUNK
import com.godhand.android.game.GameMap
import com.godhand.android.game.GroundBake
import com.godhand.android.game.TILE

/**
 * Ground renderer. Near zoom: 32 x 32 tile chunks baked once into 512 x 512 RGB_565 bitmaps kept in an LRU of
 * at most [MAX_CHUNKS]. Far zoom: one pixel per tile overview. No allocation per frame.
 */
class MapRenderer(private val map: GameMap, art: ArtConfig) {
    companion object { const val MAX_CHUNKS = 24; const val BAKES_PER_FRAME = 2 }

    private val bake = GroundBake(map, art)
    private val lru = SlotLru(MAX_CHUNKS)
    private val bitmaps = arrayOfNulls<Bitmap>(MAX_CHUNKS)
    private val scratch = IntArray(GroundBake.CHUNK_PX * GroundBake.CHUNK_PX)
    private val overview: Bitmap
    private val pixelPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }
    private val dst = RectF()
    private val src = Rect()
    private val chunkWorld = (CHUNK * TILE).toFloat()

    var overviewMode = false; private set
    val cachedChunks: Int get() = lru.used

    // visible chunk range of the current frame (for the eviction guard)
    private var vx0 = 0; private var vx1 = 0; private var vy0 = 0; private var vy1 = 0

    init {
        val px = IntArray(map.size)
        bake.bakeOverview(px)
        overview = Bitmap.createBitmap(px, map.width, map.height, Bitmap.Config.ARGB_8888)
    }

    /** Call when a tile's overview colour changes (an object disappears). */
    fun setOverviewPixel(x: Int, y: Int, argb: Int) = overview.setPixel(x, y, argb)

    private fun visible(key: Int): Boolean {
        val cx = key % map.chunksX; val cy = key / map.chunksX
        return cx in vx0..vx1 && cy in vy0..vy1
    }

    fun draw(c: Canvas, cam: Camera) {
        val hw = cam.viewW / 2f / cam.zoom
        val hh = cam.viewH / 2f / cam.zoom
        vx0 = ((cam.x - hw) / chunkWorld).toInt().coerceIn(0, map.chunksX - 1)
        vx1 = ((cam.x + hw) / chunkWorld).toInt().coerceIn(0, map.chunksX - 1)
        vy0 = ((cam.y - hh) / chunkWorld).toInt().coerceIn(0, map.chunksY - 1)
        vy1 = ((cam.y + hh) / chunkWorld).toInt().coerceIn(0, map.chunksY - 1)
        val count = (vx1 - vx0 + 1) * (vy1 - vy0 + 1)
        overviewMode = count > MAX_CHUNKS
        if (overviewMode) {
            dst.set(0f, 0f, cam.worldW, cam.worldH)
            c.drawBitmap(overview, null, dst, pixelPaint)
            return
        }
        var budget = BAKES_PER_FRAME
        val overlap = 1f / cam.zoom // hides hairline gaps between chunks at fractional zoom
        for (cy in vy0..vy1) for (cx in vx0..vx1) {
            val key = cy * map.chunksX + cx
            var slot = lru.find(key)
            if (slot < 0 && budget > 0) {
                slot = lru.take(key) { visible(it) }
                if (slot >= 0) { bakeInto(slot, cx, cy); budget-- }
            }
            val l = cx * chunkWorld; val t = cy * chunkWorld
            if (slot >= 0) {
                dst.set(l, t, l + chunkWorld + overlap, t + chunkWorld + overlap)
                c.drawBitmap(bitmaps[slot]!!, null, dst, pixelPaint)
            } else {
                // not baked yet: show the overview for this chunk, one frame or two
                src.set(cx * CHUNK, cy * CHUNK, cx * CHUNK + CHUNK, cy * CHUNK + CHUNK)
                dst.set(l, t, l + chunkWorld + overlap, t + chunkWorld + overlap)
                c.drawBitmap(overview, src, dst, pixelPaint)
            }
        }
    }

    private fun bakeInto(slot: Int, cx: Int, cy: Int) {
        bake.bakeChunk(cx, cy, scratch)
        val bmp = bitmaps[slot] ?: Bitmap.createBitmap(GroundBake.CHUNK_PX, GroundBake.CHUNK_PX, Bitmap.Config.RGB_565)
            .also { bitmaps[slot] = it }
        bmp.setPixels(scratch, 0, GroundBake.CHUNK_PX, 0, 0, GroundBake.CHUNK_PX, GroundBake.CHUNK_PX)
    }
}
