package com.godhand.android.game

/** xorshift64*: the sim's own random stream (never Math.random), seeded from the map seed. */
class SimRng(seed: Long) {
    var state: Long = if (seed == 0L) 0x9E3779B97F4A7C15uL.toLong() else seed

    fun nextLong(): Long {
        var x = state
        x = x xor (x ushr 12)
        x = x xor (x shl 25)
        x = x xor (x ushr 27)
        state = x
        return x * 2685821657736338717L
    }

    fun nextInt(bound: Int): Int = ((nextLong() ushr 33) % bound).toInt()
    fun nextFloat(): Float = (nextLong() ushr 40).toInt() / 16777216f
    fun range(a: Float, b: Float): Float = a + (b - a) * nextFloat()
}
