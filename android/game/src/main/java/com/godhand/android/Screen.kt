package com.godhand.android

import android.graphics.Canvas
import android.view.MotionEvent

/** One full-screen mode of the game (arena, play session). The host (GameView) owns the frame loop. */
interface Screen {
    fun resize(w: Int, h: Int)
    fun update(dt: Float)
    fun draw(c: Canvas)
    fun onTouch(e: MotionEvent)
    /** Return true if the screen handled Back itself; false lets the host go to the menu. */
    fun onBack(): Boolean = false
    fun onShow() {}
}
