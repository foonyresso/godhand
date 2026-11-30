package com.godhand.android.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader

/**
 * One soft glow behind the picked object. Single system for people, buildings, trees, boulders
 * and any future interactive thing. To support a new kind of object:
 *  1. add a `KIND_*` constant,
 *  2. call [select] with (kind, id) when the player taps it,
 *  3. in that object's draw code call `highlight.drawBehind(c, KIND_X, id, cx, cy, w, h)` before its sprite.
 */
class Highlight {
    companion object {
        const val KIND_NONE = 0
        const val KIND_PERSON = 1
        const val KIND_BUILDING = 2
        /** Tree or boulder; id = tileY * mapWidth + tileX. */
        const val KIND_TILE = 3

        private const val COLOR = 0xFFE6A0 // warm soft light, no alpha bits
    }

    var kind = KIND_NONE; private set
    var id = -1; private set
    private var t = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(Color.argb(150, 255, 230, 160), Color.argb(70, 255, 220, 140), Color.argb(0, 255, 210, 120)),
        floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
    )

    fun select(kind: Int, id: Int) { this.kind = kind; this.id = id }
    fun clear() { kind = KIND_NONE; id = -1 }
    fun matches(kind: Int, id: Int) = this.kind == kind && this.id == id

    /** Advance the slow breathing pulse (seconds). */
    fun update(dt: Float) { t += dt }

    /** Glow centred at (cx, cy), roughly [w] x [h] world units. Call before drawing the object's sprite. */
    fun drawBehind(c: Canvas, kind: Int, id: Int, cx: Float, cy: Float, w: Float, h: Float) {
        if (!matches(kind, id)) return
        val pulse = 0.88f + 0.12f * Math.sin(t * 3.0).toFloat()
        paint.shader = shader
        c.save()
        c.translate(cx, cy)
        c.scale(w * 0.8f * pulse, h * 0.8f * pulse)
        c.drawCircle(0f, 0f, 1f, paint)
        c.restore()
    }
}
