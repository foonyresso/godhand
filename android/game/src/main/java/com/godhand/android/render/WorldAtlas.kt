package com.godhand.android.render

import android.graphics.Bitmap
import android.graphics.Rect
import com.godhand.android.content.ArtConfig
import com.godhand.android.content.CELL

/** Sprite atlas built from art_world.json. Nearest-neighbour filtering at draw time. */
class WorldAtlas(art: ArtConfig) {
    private val peopleArt = art.people
    private val personRects: Array<Rect>
    val bitmap: Bitmap
    private val rects = HashMap<String, Array<Rect>>()
    private val sizes = HashMap<String, IntArray>()

    init {
        val names = art.sprites.keys.sorted()
        val ws = ArrayList<Int>(); val hs = ArrayList<Int>()
        for (n in names) { val s = art.sprites.getValue(n); for (f in s.frames) { ws.add(s.wPx); hs.add(s.hPx) } }
        val personCells = peopleArt.frames.size * 2 // every frame twice: facing right and mirrored
        for (i in 0 until personCells) { ws.add(CELL); hs.add(CELL) }
        val packed = AtlasPack.pack(ws.toIntArray(), hs.toIntArray(), 512)
        val height = maxOf(packed.height, 1)
        bitmap = Bitmap.createBitmap(512, height, Bitmap.Config.ARGB_8888)
        val mirror = IntArray(CELL * CELL)
        var k = 0
        for (n in names) {
            val s = art.sprites.getValue(n)
            sizes[n] = intArrayOf(s.wPx, s.hPx)
            rects[n] = Array(s.frames.size) { f ->
                val x = packed.x[k]; val y = packed.y[k]; k++
                bitmap.setPixels(s.frames[f], 0, s.wPx, x, y, s.wPx, s.hPx)
                Rect(x, y, x + s.wPx, y + s.hPx)
            }
        }
        val pr = ArrayList<Rect>()
        for (f in peopleArt.frames.indices) for (face in 0..1) {
            val x = packed.x[k]; val y = packed.y[k]; k++
            val px = peopleArt.frames[f]
            if (face == 1) { for (yy in 0 until CELL) for (xx in 0 until CELL) mirror[yy * CELL + xx] = px[yy * CELL + (CELL - 1 - xx)] }
            bitmap.setPixels(if (face == 1) mirror else px, 0, CELL, x, y, CELL, CELL)
            pr.add(Rect(x, y, x + CELL, y + CELL))
        }
        personRects = pr.toTypedArray()
    }

    /** Rect of a person frame; face 0 = right, 1 = left (mirrored copy). */
    fun person(sex: Int, skin: Int, hair: Int, face: Int, frame: Int): Rect =
        personRects[peopleArt.index(sex, skin, hair, frame) * 2 + face]

    fun rect(id: String, frame: Int): Rect = rects.getValue(id).let { it[frame % it.size] }
    fun frames(id: String): Int = rects.getValue(id).size
    fun width(id: String) = sizes.getValue(id)[0]
    fun height(id: String) = sizes.getValue(id)[1]
}
