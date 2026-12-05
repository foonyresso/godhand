package com.godhand.android.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.godhand.android.content.BuildingsConfig
import com.godhand.android.game.B_DONE
import com.godhand.android.game.GameSim
import com.godhand.android.game.KIND_STONE
import com.godhand.android.game.KIND_WOOD
import com.godhand.android.game.PERSON_CAP
import com.godhand.android.game.KIND_FOOD
import com.godhand.android.game.S_DEAD
import com.godhand.android.game.S_SLEEP
import com.godhand.android.game.S_BUILD
import com.godhand.android.game.S_DEPOSIT
import com.godhand.android.game.S_IDLE
import com.godhand.android.game.S_WORK_NODE
import com.godhand.android.game.TILE

/** Buildings and people, drawn row by row between the trees (called from MapRenderer.drawObjects). */
class WorldView(private val sim: GameSim, private val atlas: WorldAtlas, private val highlight: Highlight) : MapRenderer.RowHook {
    private val map = sim.map
    private val rowHead = IntArray(map.height) { -1 }
    private val next = IntArray(PERSON_CAP)
    private val ix = FloatArray(PERSON_CAP)
    private val iy = FloatArray(PERSON_CAP)
    private val dst = RectF()
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }
    private val fill = Paint()
    private val pts = FloatArray(PERSON_CAP * 2)
    private var alpha = 1f
    private val bldRect = Rect()

    // buildings keyed by their bottom row
    private val bldRowHead = IntArray(map.height) { -1 }
    private val bldNext = IntArray(com.godhand.android.game.BUILDING_CAP)

    /** Interpolate positions and bucket the visible people and buildings by tile row. Call once per frame. */
    fun prepare(cam: Camera, alpha: Float) {
        this.alpha = alpha
        java.util.Arrays.fill(rowHead, -1)
        java.util.Arrays.fill(bldRowHead, -1)
        val hw = cam.viewW / 2f / cam.zoom + 24f
        val hh = cam.viewH / 2f / cam.zoom + 24f
        val pp = sim.people
        for (p in 0 until pp.count) {
            val x = pp.prevX[p] + (pp.x[p] - pp.prevX[p]) * alpha
            val y = pp.prevY[p] + (pp.y[p] - pp.prevY[p]) * alpha
            ix[p] = x; iy[p] = y
            if (x < cam.x - hw || x > cam.x + hw || y < cam.y - hh || y > cam.y + hh) continue
            val row = (y / TILE).toInt().coerceIn(0, map.height - 1)
            next[p] = rowHead[row]; rowHead[row] = p
        }
        val b = sim.buildings
        for (i in 0 until b.count) {
            if (!b.alive[i]) continue
            val row = b.ty[i] + b.h[i] - 1
            bldNext[i] = bldRowHead[row]; bldRowHead[row] = i
        }
    }

    /** Interpolated position of a person from the last prepare(). */
    fun personX(p: Int) = ix[p]
    fun personY(p: Int) = iy[p]

    /** Far zoom: people as dots, buildings as filled squares. */
    fun drawDots(c: Canvas, cam: Camera) {
        val pp = sim.people
        var n = 0
        for (p in 0 until pp.count) { pts[n++] = ix[p]; pts[n++] = iy[p] - 4f }
        fill.color = Color.rgb(255, 235, 120)
        fill.strokeWidth = maxOf(6f, 3f / cam.zoom)
        fill.strokeCap = Paint.Cap.SQUARE
        c.drawPoints(pts, 0, n, fill)
        val b = sim.buildings
        fill.style = Paint.Style.FILL
        for (i in 0 until b.count) {
            if (!b.alive[i]) continue
            fill.color = if (sim.bcfg.types[b.type[i]].id == "wreck") Color.rgb(120, 140, 160) else Color.rgb(200, 120, 60)
            c.drawRect(b.tx[i] * TILE.toFloat(), b.ty[i] * TILE.toFloat(), (b.tx[i] + b.w[i]) * TILE.toFloat(), (b.ty[i] + b.h[i]) * TILE.toFloat(), fill)
        }
    }

    override fun drawRow(c: Canvas, row: Int) {
        var i = bldRowHead[row]
        while (i >= 0) { drawBuilding(c, i); i = bldNext[i] }
        var p = rowHead[row]
        while (p >= 0) { drawPerson(c, p); p = next[p] }
    }

    private fun drawBuilding(c: Canvas, i: Int) {
        val b = sim.buildings
        val id = sim.bcfg.types[b.type[i]].id
        val site = b.state[i].toInt() != B_DONE
        val name: String
        val frame: Int
        when (id) {
            "campfire" -> if (site) { name = "campfire_site"; frame = 0 } else { name = "campfire"; frame = (sim.time * 6f).toInt() and 1 }
            "hut" -> { name = "hut"; frame = if (site) minOf(2, (b.progress[i] / b.work[i].coerceAtLeast(0.01f) * 3f).toInt()) else 3 }
            "woodpost", "stonepost" -> { name = id; frame = if (site) minOf(1, (b.progress[i] / b.work[i].coerceAtLeast(0.01f) * 2f).toInt()) else 2 }
            "shed" -> { name = "shed"; frame = if (site) minOf(1, (b.progress[i] / b.work[i].coerceAtLeast(0.01f) * 2f).toInt()) else 2 }
            else -> { name = id; frame = 0 }
        }
        val l = b.tx[i] * TILE.toFloat()
        val bottom = (b.ty[i] + b.h[i]) * TILE.toFloat()
        val sprH = atlas.height(name).toFloat()
        val sprW = atlas.width(name).toFloat()
        highlight.drawBehind(c, Highlight.KIND_BUILDING, i, l + sprW / 2f, bottom - sprH * 0.4f, sprW * 1.1f, sprH * 0.9f)
        dst.set(l, bottom - sprH, l + atlas.width(name), bottom)
        c.drawBitmap(atlas.bitmap, atlas.rect(name, frame), dst, paint)
    }

    private fun drawPerson(c: Canvas, p: Int) {
        val pp = sim.people
        val st = pp.state[p].toInt()
        val moving = pp.x[p] != pp.prevX[p] || pp.y[p] != pp.prevY[p]
        val frame = when {
            st == S_WORK_NODE || st == S_BUILD -> 3 + ((sim.time * 4f).toInt() and 1)
            moving -> 1 + ((sim.time * 6f + p).toInt() and 1)
            else -> 0
        }
        val bob = if (moving) Math.abs(Math.sin((sim.time * 12f + p).toDouble())).toFloat() * 1.5f else 0f
        val x = ix[p]; val y = iy[p] - bob
        highlight.drawBehind(c, Highlight.KIND_PERSON, p, x, y - 7f, 20f, 22f)
        val k = if (sim.familyOn && p < sim.realCount && sim.isChild(p)) sim.fam.childScale.toFloat() else 1f // children are smaller
        dst.set(x - 8f * k, y - 15f * k, x + 8f * k, y + 1f)
        val lying = st == S_SLEEP || st == S_DEAD
        paint.alpha = if (st == S_DEAD) 120 else 255
        if (lying) { c.save(); c.rotate(if (pp.facing[p].toInt() == 0) 90f else -90f, x, y) }
        c.drawBitmap(
            atlas.bitmap,
            atlas.person(pp.sex[p].toInt(), pp.skin[p].toInt(), pp.hair[p].toInt(), pp.facing[p].toInt(), frame),
            dst, paint,
        )
        if (lying) c.restore()
        paint.alpha = 255
        if (st == S_SLEEP) {
            fill.style = Paint.Style.FILL
            fill.color = Color.rgb(230, 235, 255)
            fill.textSize = 7f
            val zz = ((sim.time * 1.5f + p).toInt() and 1) * 3f
            c.drawText("z", x + 6f, y - 14f - zz, fill)
        }
        if (st == S_DEAD) return
        val kind = pp.carryKind[p].toInt()
        if (kind != 0 && pp.carryAmt[p] > 0) {
            fill.style = Paint.Style.FILL
            fill.color = if (kind == KIND_WOOD) Color.rgb(150, 100, 50) else if (kind == KIND_FOOD) Color.rgb(216, 51, 74) else Color.rgb(170, 170, 178)
            c.drawRect(x - 3f, y - 21f, x + 3f, y - 16f, fill)
        }
    }
}
