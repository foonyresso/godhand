package com.godhand.android.game

/** Fixed-step accumulator. Speeds: 0 (pause), 1, 2, 5. At most [maxSteps] steps per frame; alpha is for interpolation. */
class SimClock(val step: Float = 1f / 30f, private val maxSteps: Int = 8) {
    var speed = 1
    private var acc = 0f
    var alpha = 0f; private set
    var stepsLastFrame = 0; private set

    fun advance(frameDt: Float, doStep: (Float) -> Unit): Int {
        var n = 0
        if (speed > 0) {
            acc += frameDt.coerceAtMost(0.25f) * speed
            while (acc >= step && n < maxSteps) { doStep(step); acc -= step; n++ }
            if (n == maxSteps && acc > step) acc = 0f // too far behind: drop the backlog instead of spiralling
        }
        alpha = if (speed > 0) (acc / step).coerceIn(0f, 1f) else 1f
        stepsLastFrame = n
        return n
    }
}
