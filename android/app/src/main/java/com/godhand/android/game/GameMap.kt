package com.godhand.android.game

import com.godhand.android.content.WorldConfig

const val TILE = 16 // world units per tile
const val CHUNK = 32 // tiles per chunk side

/**
 * Dense tile layers, allocated once. Index = y * width + x.
 * ground: ground type; obj: 0 none, 1 tree, 2 boulder; objAmt: resource left;
 * bld: building id + 1; nav: 1 = walkable (derived); reservedBy: person id + 1.
 */
class GameMap(val cfg: WorldConfig, val seed: Long) {
    val width = cfg.mapW
    val height = cfg.mapH
    val size = width * height
    val ground = ByteArray(size)
    val obj = ByteArray(size)
    val objAmt = ByteArray(size)
    val bld = ShortArray(size)
    val nav = ByteArray(size)
    val reservedBy = ShortArray(size)

    val chunksX = width / CHUNK
    val chunksY = height / CHUNK
    /** Count of resource objects per chunk, by object byte (index 0 unused). */
    val chunkNodes: Array<ShortArray> = Array(cfg.objects.size + 1) { ShortArray(chunksX * chunksY) }

    /** Landing spot found by the generator (tile coordinates). -1 until set. */
    var landingX = -1
    var landingY = -1

    /** Bumped every time nav changes, so walkers know to re-check their path. */
    var navVersion = 0

    private val groundWalk = BooleanArray(cfg.ground.size) { cfg.ground[it].walkable }
    private val objBlocks = BooleanArray(cfg.objects.size + 1) { it > 0 && cfg.objects[it - 1].blocks }

    fun idx(x: Int, y: Int) = y * width + x
    fun inside(x: Int, y: Int) = x in 0 until width && y in 0 until height
    fun chunkOf(x: Int, y: Int) = (y / CHUNK) * chunksX + (x / CHUNK)

    fun recomputeNav(i: Int) {
        val o = obj[i].toInt()
        val walk = groundWalk[ground[i].toInt()] && !objBlocks[o] && bld[i].toInt() == 0
        nav[i] = if (walk) 1 else 0
    }

    fun recomputeAllNav() {
        for (i in 0 until size) recomputeNav(i)
        navVersion++
    }

    fun isWalkable(x: Int, y: Int) = inside(x, y) && nav[idx(x, y)].toInt() == 1

    /** Tiles whose overview colour changed since the renderer last looked (objects appearing or vanishing). */
    val dirty = IntArray(4096)
    var dirtyCount = 0
    var dirtyOverflow = false

    private fun markDirty(i: Int) { if (dirtyCount < dirty.size) dirty[dirtyCount++] = i else dirtyOverflow = true }

    fun setObject(x: Int, y: Int, type: Int, amount: Int) {
        val i = idx(x, y)
        val old = obj[i].toInt()
        if (old != 0) { val c = chunkOf(x, y); chunkNodes[old][c] = (chunkNodes[old][c] - 1).toShort() }
        obj[i] = type.toByte()
        objAmt[i] = amount.toByte()
        if (type != 0) { val c = chunkOf(x, y); chunkNodes[type][c] = (chunkNodes[type][c] + 1).toShort() }
        recomputeNav(i)
        navVersion++
        markDirty(i)
    }

    /** FNV-1a over every layer: equal maps give equal hashes. */
    fun hash(): Long {
        var h = -3750763034362895579L
        fun mix(b: Int) { h = (h xor (b.toLong() and 0xff)) * 1099511628211L }
        for (i in 0 until size) {
            mix(ground[i].toInt()); mix(obj[i].toInt()); mix(objAmt[i].toInt())
            mix(bld[i].toInt()); mix(bld[i].toInt() shr 8); mix(nav[i].toInt())
        }
        return h
    }

    companion object {
        /** Bytes per tile for the layers plus the reservation layer (asserted by the memory test). */
        const val BYTES_PER_TILE = 1 + 1 + 1 + 2 + 1 + 2
        fun layerBytes(w: Int, h: Int) = w.toLong() * h * BYTES_PER_TILE
        fun astarScratchBytes(w: Int, h: Int) = w.toLong() * h * 12
        fun overviewBytes(w: Int, h: Int) = w.toLong() * h * 4
    }
}
