package com.godhand.android.ui

import android.content.Context
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import com.godhand.android.render.Camera
import kotlin.math.hypot

/** Drag to pan, pinch to zoom, short touch = tap. Shared by every screen with a camera. */
class CameraGestures(context: Context, private val cam: Camera, private val onTap: (Float, Float) -> Unit) {
    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            // zoom around the point between the fingers: the world point under it stays put
            cam.zoomAt(d.scaleFactor, d.focusX, d.focusY)
            return true
        }
    })
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false

    fun onTouch(e: MotionEvent) {
        scaler.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y; moved = false
            }
            // finger count changed: reset the anchor, otherwise the map jumps
            MotionEvent.ACTION_POINTER_DOWN -> moved = true
            MotionEvent.ACTION_POINTER_UP -> {
                moved = true
                val i = if (e.actionIndex == 0) 1 else 0
                lastX = e.getX(i); lastY = e.getY(i)
            }
            MotionEvent.ACTION_MOVE -> if (e.pointerCount == 1 && !scaler.isInProgress) {
                if (hypot(e.x - downX, e.y - downY) > 24f) moved = true
                if (moved) cam.panPixels(e.x - lastX, e.y - lastY)
                lastX = e.x; lastY = e.y
            } else moved = true
            MotionEvent.ACTION_UP -> if (!moved) onTap(e.x, e.y)
        }
    }
}
