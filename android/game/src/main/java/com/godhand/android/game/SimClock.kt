package com.godhand.android.game

/** Fixed-step accumulator. Speeds: 0 (pause), 1, 2, 5. At most [maxSteps] steps per frame; alpha is for interpolation. */
class SimClock(val step: Float = 1f / 30f, var maxSteps: Int = 8) {
    /** Optional wall-clock limit for the steps of one frame (fast debug speeds); 0 = none. */
    var budgetNanos = 0L
    var speed = 1
    private var acc = 0f
    var alpha = 0f; private set
    var stepsLastFrame = 0; private set

    fun advance(frameDt: Float, doStep: (Float) -> Unit): Int {
        var n = 0
        if (speed > 0) {
            acc += frameDt.coerceAtMost(0.25f) * speed
            val t0 = if (budgetNanos > 0L) System.nanoTime() else 0L
            while (acc >= step && n < maxSteps && (budgetNanos == 0L || System.nanoTime() - t0 < budgetNanos)) { doStep(step); acc -= step; n++ }
            if (acc > step) acc = 0f // too far behind: drop the backlog instead of spiralling
        }
        alpha = if (speed > 0) (acc / step).coerceIn(0f, 1f) else 1f
        stepsLastFrame = n
        return n
    }
}
