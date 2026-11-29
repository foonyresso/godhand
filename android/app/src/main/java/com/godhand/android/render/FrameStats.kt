package com.godhand.android.render

/** Ring of recent frame times; p95 shows spikes that an average FPS hides. */
class FrameStats(private val size: Int = 300) {
    private val ring = FloatArray(size)
    private val scratch = FloatArray(size)
    private var n = 0
    private var pos = 0

    fun add(ms: Float) { ring[pos] = ms; pos = (pos + 1) % size; if (n < size) n++ }

    fun avg(): Float { if (n == 0) return 0f; var s = 0f; for (i in 0 until n) s += ring[i]; return s / n }

    fun percentile(p: Float): Float {
        if (n == 0) return 0f
        System.arraycopy(ring, 0, scratch, 0, n)
        java.util.Arrays.sort(scratch, 0, n)
        return scratch[((n - 1) * p).toInt().coerceIn(0, n - 1)]
    }
    fun p95() = percentile(0.95f)
}
