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
    val atlas = WorldAtlas(art)
    private val treeFrames = atlas.frames("tree")
    private val boulderFrames = atlas.frames("boulder")
    private val aSrcTree = Array(treeFrames) { atlas.rect("tree", it) }
    private val aSrcBoulder = Array(boulderFrames) { atlas.rect("boulder", it) }
    private val bushFrames = atlas.frames("bush")
    private val aSrcBush = Array(bushFrames) { atlas.rect("bush", it) }
    private val aSrcBare = Array(atlas.frames("bush_bare")) { atlas.rect("bush_bare", it) }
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
        // createBitmap(colors, ...) дає незмінну картинку, а setPixel/setPixels потребують змінної
        overview = Bitmap.createBitmap(map.width, map.height, Bitmap.Config.ARGB_8888)
        overview.setPixels(px, 0, map.width, 0, 0, map.width, map.height)
    }

    /** Call when a tile's overview colour changes (an object disappears). */
    fun refreshOverviewPixel(x: Int, y: Int) = overview.setPixel(x, y, bake.overviewColor(map.idx(x, y)))

    /** Forget every baked chunk and rebuild the overview (after the crash changed the ground). */
    fun invalidateAll() { lru.clear(); refreshOverview() }

    fun refreshOverview() {
        val px = IntArray(map.size)
        bake.bakeOverview(px)
        overview.setPixels(px, 0, map.width, 0, 0, map.width, map.height)
    }

    /** Draws trees and boulders of the visible tile rectangle, row by row (bottom rows over top rows). */
    var highlight: Highlight? = null

    fun drawObjects(c: Canvas, cam: Camera, hook: RowHook? = null) {
        if (overviewMode) return
        val hw = cam.viewW / 2f / cam.zoom
        val hh = cam.viewH / 2f / cam.zoom
        val x0 = ((cam.x - hw) / TILE).toInt().coerceIn(0, map.width - 1)
        val x1 = ((cam.x + hw) / TILE).toInt().coerceIn(0, map.width - 1)
        val y0 = ((cam.y - hh) / TILE).toInt().coerceIn(0, map.height - 1)
        // trees are two tiles tall, so rows just below the screen still show their crowns
        val y1 = (((cam.y + hh) / TILE).toInt() + 2).coerceIn(0, map.height - 1)
        val seed = map.seed.toInt()
        for (ty in y0..y1) {
            val base = ty * map.width
            for (tx in x0..x1) {
                val o = map.obj[base + tx].toInt()
                if (o == 0) continue
                val v = (com.godhand.android.game.Noise.hash(tx, ty, seed) ushr 5)
                val left = tx * TILE.toFloat()
                val bottom = (ty + 1) * TILE.toFloat()
                if (o == 1) {
                    highlight?.drawBehind(c, Highlight.KIND_TILE, base + tx, left + 8f, bottom - 14f, 24f, 34f)
                    dst.set(left, bottom - 32f, left + 16f, bottom)
                    c.drawBitmap(atlas.bitmap, aSrcTree[v % treeFrames], dst, pixelPaint)
                } else {
                    highlight?.drawBehind(c, Highlight.KIND_TILE, base + tx, left + 8f, bottom - 7f, 20f, 16f)
                    dst.set(left, bottom - 16f, left + 16f, bottom)
                    // object bytes follow world.json: 1 tree, 2 boulder, 3 bush, 4 bare bush
                    val src = when (o) { 3 -> aSrcBush[v % bushFrames]; 4 -> aSrcBare[0]; else -> aSrcBoulder[v % boulderFrames] }
                    c.drawBitmap(atlas.bitmap, src, dst, pixelPaint)
                }
            }
            hook?.drawRow(c, ty)
        }
    }

    fun interface RowHook { fun drawRow(c: Canvas, row: Int) }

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
