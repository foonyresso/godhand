package com.godhand.android.render

/** Shelf packer for the sprite atlas: places w x h rectangles left to right in rows. Pure, no Android. */
object AtlasPack {
    class Result(val x: IntArray, val y: IntArray, val height: Int)

    fun pack(w: IntArray, h: IntArray, maxW: Int): Result {
        val xs = IntArray(w.size)
        val ys = IntArray(w.size)
        var cx = 0; var cy = 0; var rowH = 0
        for (i in w.indices) {
            require(w[i] <= maxW) { "sprite wider than the atlas" }
            if (cx + w[i] > maxW) { cx = 0; cy += rowH; rowH = 0 }
            xs[i] = cx; ys[i] = cy
            cx += w[i]
            if (h[i] > rowH) rowH = h[i]
        }
        return Result(xs, ys, cy + rowH)
    }
}
