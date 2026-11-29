package com.godhand.android.render

import android.graphics.Bitmap
import android.graphics.Rect
import com.godhand.android.content.ArtConfig

/** Sprite atlas built from art_world.json. Nearest-neighbour filtering at draw time. */
class WorldAtlas(art: ArtConfig) {
    val bitmap: Bitmap
    private val rects = HashMap<String, Array<Rect>>()
    private val sizes = HashMap<String, IntArray>()

    init {
        val names = art.sprites.keys.sorted()
        val ws = ArrayList<Int>(); val hs = ArrayList<Int>()
        for (n in names) { val s = art.sprites.getValue(n); for (f in s.frames) { ws.add(s.wPx); hs.add(s.hPx) } }
        val packed = AtlasPack.pack(ws.toIntArray(), hs.toIntArray(), 512)
        val height = maxOf(packed.height, 1)
        bitmap = Bitmap.createBitmap(512, height, Bitmap.Config.ARGB_8888)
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
    }

    fun rect(id: String, frame: Int): Rect = rects.getValue(id).let { it[frame % it.size] }
    fun frames(id: String): Int = rects.getValue(id).size
    fun width(id: String) = sizes.getValue(id)[0]
    fun height(id: String) = sizes.getValue(id)[1]
}
