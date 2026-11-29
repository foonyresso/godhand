package com.godhand.android.render

/**
 * Camera: centre (x, y) in world units and a zoom factor. Pure math, no Android imports.
 * Used by the arena (loose clamp, as before) and by the map screen (strict clamp: no void shows).
 */
class Camera(var worldW: Float, var worldH: Float, var strict: Boolean = false) {
    var x = worldW / 2f
    var y = worldH / 2f
    var zoom = 1f
    var viewW = 0
    var viewH = 0
    var minZoom = 0.15f
    var maxZoom = 4f

    fun setView(w: Int, h: Int) {
        viewW = w; viewH = h
        if (strict) minZoom = minZoomToCover()
        zoom = zoom.coerceIn(minZoom, maxZoom)
        clamp()
    }

    /** Zoom at which the whole map just covers the screen. */
    fun minZoomToCover(): Float =
        if (viewW <= 0 || viewH <= 0) 0.15f else maxOf(viewW / worldW, viewH / worldH)

    fun toWorldX(sx: Float) = (sx - viewW / 2f) / zoom + x
    fun toWorldY(sy: Float) = (sy - viewH / 2f) / zoom + y
    fun toScreenX(wx: Float) = (wx - x) * zoom + viewW / 2f
    fun toScreenY(wy: Float) = (wy - y) * zoom + viewH / 2f

    /** Zoom by [factor] keeping the world point under screen point (fx, fy) in place. */
    fun zoomAt(factor: Float, fx: Float, fy: Float) {
        val wx = toWorldX(fx)
        val wy = toWorldY(fy)
        zoom = (zoom * factor).coerceIn(minZoom, maxZoom)
        x = wx - (fx - viewW / 2f) / zoom
        y = wy - (fy - viewH / 2f) / zoom
        clamp()
    }

    fun panPixels(dx: Float, dy: Float) {
        x -= dx / zoom
        y -= dy / zoom
        clamp()
    }

    fun centerOn(wx: Float, wy: Float, newZoom: Float = zoom) {
        zoom = newZoom.coerceIn(minZoom, maxZoom)
        x = wx; y = wy
        clamp()
    }

    fun clamp() {
        if (!strict || viewW <= 0) {
            x = x.coerceIn(0f, worldW)
            y = y.coerceIn(0f, worldH)
            return
        }
        val hw = viewW / 2f / zoom
        val hh = viewH / 2f / zoom
        x = if (hw * 2f >= worldW) worldW / 2f else x.coerceIn(hw, worldW - hw)
        y = if (hh * 2f >= worldH) worldH / 2f else y.coerceIn(hh, worldH - hh)
    }
}
