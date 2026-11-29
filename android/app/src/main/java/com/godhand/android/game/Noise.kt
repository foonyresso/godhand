package com.godhand.android.game

/** Integer-hash value noise. No java.util.Random, so the same seed gives the same map everywhere. */
object Noise {
    fun hash(x: Int, y: Int, seed: Int): Int {
        var h = x * 374761393 + y * 668265263 + seed * 0x27d4eb2f
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }

    /** Uniform value in [0, 1) for a lattice point. */
    fun rand01(x: Int, y: Int, seed: Int): Float = (hash(x, y, seed) ushr 8) / 16777216f

    private fun smooth(t: Float) = t * t * (3f - 2f * t)

    fun value(x: Float, y: Float, seed: Int): Float {
        val x0 = Math.floor(x.toDouble()).toInt()
        val y0 = Math.floor(y.toDouble()).toInt()
        val fx = smooth(x - x0)
        val fy = smooth(y - y0)
        val a = rand01(x0, y0, seed)
        val b = rand01(x0 + 1, y0, seed)
        val c = rand01(x0, y0 + 1, seed)
        val d = rand01(x0 + 1, y0 + 1, seed)
        val top = a + (b - a) * fx
        val bot = c + (d - c) * fx
        return top + (bot - top) * fy
    }

    /** Fractal sum of [octaves] layers, normalised to [0, 1). */
    fun fbm(x: Float, y: Float, seed: Int, octaves: Int): Float {
        var sum = 0f
        var amp = 1f
        var norm = 0f
        var f = 1f
        for (o in 0 until octaves) {
            sum += value(x * f, y * f, seed + o * 101) * amp
            norm += amp
            amp *= 0.5f
            f *= 2f
        }
        return sum / norm
    }
}
