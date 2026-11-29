package com.godhand.android.game

import com.godhand.android.content.ArtConfig
import com.godhand.android.content.CELL

/** Bakes ground tiles into pixel buffers. Pure, so it is unit-tested; the renderer only uploads the result. */
class GroundBake(private val map: GameMap, art: ArtConfig) {
    private val tiles = map.cfg.ground.map { art.tiles.getValue(it.id).variants }
    /** Overview colour of each ground type (1 px per tile). */
    private val overview = IntArray(map.cfg.ground.size) { map.cfg.ground[it].colors[0] }

    companion object {
        const val CHUNK_PX = CHUNK * CELL
        fun chunkBytes565() = CHUNK_PX * CHUNK_PX * 2
    }

    fun variantAt(x: Int, y: Int, count: Int): Int = (Noise.hash(x, y, map.seed.toInt()) ushr 6) % count

    /** Fill [out] (CHUNK_PX x CHUNK_PX ARGB) with the ground of chunk (cx, cy). */
    fun bakeChunk(cx: Int, cy: Int, out: IntArray) {
        for (ty in 0 until CHUNK) for (tx in 0 until CHUNK) {
            val x = cx * CHUNK + tx
            val y = cy * CHUNK + ty
            val vs = tiles[map.ground[map.idx(x, y)].toInt()]
            val px = vs[variantAt(x, y, vs.size)]
            for (r in 0 until CELL) System.arraycopy(px, r * CELL, out, (ty * CELL + r) * CHUNK_PX + tx * CELL, CELL)
        }
    }

    /** One pixel per tile, for far zoom. */
    fun bakeOverview(out: IntArray) {
        for (i in 0 until map.size) out[i] = overview[map.ground[i].toInt()]
    }
}
