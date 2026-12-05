package com.godhand.android.ui

import android.graphics.Canvas
import android.graphics.Color
import android.view.MotionEvent
import android.graphics.Paint
import android.graphics.RectF
import com.godhand.android.game.*
import com.godhand.android.render.Camera

/**
 * The card of one person, opened by a tap on them. Replaces the activity list: it never grows with the
 * number of people. Needs (food, sleep), family tree and the rest arrive in later stages (see docs/stages).
 */
class PersonCard {
    /** Selected person index, or -1. */
    var selected = -1; private set
    private val box = RectF()
    private val closeBtn = RectF()
    private var downInside = false

    val isOpen get() = selected >= 0

    private val treeBtn = RectF()
    private var treeOpen = false
    private class NodeRect(val rect: RectF, val person: Int)
    private val nodeRects = ArrayList<NodeRect>()
    private var tree: List<Kinship.TreeRow> = emptyList()
    private var treeFor = -1
    private var treeCount = -1
    private var kin: List<String> = emptyList()
    private var kinFor = -1
    private var kinCount = -1

    fun select(p: Int) { selected = p }
    fun close() { selected = -1; treeOpen = false }

    fun layout(w: Int, h: Int) {
        val cw = minOf(w - 32f, 640f)
        box.set(w - 16f - cw, 176f, w - 16f, minOf(h - 120f, 176f + 860f))
        closeBtn.set(box.right - 70f, box.top + 12f, box.right - 12f, box.top + 66f)
        treeBtn.set(box.right - 290f, box.top + 12f, box.right - 82f, box.top + 66f)
    }

    fun hit(x: Float, y: Float) = isOpen && box.contains(x, y)

    /** Picks the real person nearest to the tap within a finger radius. Returns the index or -1. */
    fun pick(sim: GameSim, cam: Camera, sx: Float, sy: Float): Int {
        var best = -1
        var bestD = 56f * 56f
        val pp = sim.people
        for (p in 0 until sim.realCount) {
            val dx = cam.toScreenX(pp.x[p]) - sx
            val dy = cam.toScreenY(pp.y[p] - 8f) - sy
            val d = dx * dx + dy * dy
            if (d < bestD) { bestD = d; best = p }
        }
        return best
    }

    /** Touches that started inside the card are ours (no camera pan). Returns true if consumed. */
    fun onTouch(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) downInside = hit(e.x, e.y)
        if (!downInside) return false
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            if (closeBtn.contains(e.x, e.y)) close()
            else if (treeBtn.contains(e.x, e.y)) treeOpen = !treeOpen
            else if (treeOpen) for (n in nodeRects) if (n.rect.contains(e.x, e.y)) { selected = n.person; break } // walk the tree: any relative, even a dead one
        }
        return true
    }

    fun draw(c: Canvas, p: Paint, sim: GameSim) {
        val i = selected
        if (i < 0 || i >= sim.realCount) { selected = -1; return }
        val pp = sim.people
        UiStyle.panel(c, p, box.left, box.top, box.right, box.bottom)
        UiStyle.button(c, p, closeBtn, "X", size = 28f)
        UiStyle.button(c, p, treeBtn, if (treeOpen) "Картка" else "Родовід", active = treeOpen, size = 26f)
        if (treeOpen) { drawTree(c, p, sim, i); return }
        val x = box.left + 24f
        var y = box.top + 56f
        p.textAlign = Paint.Align.LEFT
        p.color = Color.WHITE
        p.textSize = 40f
        c.drawText(sim.nameOf(i), x, y, p)
        y += 46f
        p.textSize = 28f
        p.color = Color.rgb(200, 200, 215)
        val child = sim.familyOn && sim.isChild(i)
        val sexText = if (child) (if (pp.sex[i].toInt() == 0) "Хлопчик" else "Дівчинка") else (if (pp.sex[i].toInt() == 0) "Чоловік" else "Жінка")
        c.drawText("$sexText, ${pp.age[i]} р." + if (pp.state[i].toInt() == S_DEAD) " (помер${if (pp.sex[i].toInt() == 0) "" else "ла"})" else if (pp.dueAt[i] > 0.0) ", чекає дитину" else "", x, y, p)
        y += 40f
        p.textSize = 22f
        p.color = Color.rgb(170, 175, 190)
        c.drawText(sim.bookLine(i).substringAfter(", "), x, y, p)
        y += 28f
        // kin names (mother, brother, aunt, wife ...): recomputed only when the person or the number of people changes
        if (kinFor != i || kinCount != sim.realCount) { kin = sim.kinLines(i); kinFor = i; kinCount = sim.realCount }
        p.textSize = 20f
        p.color = Color.rgb(190, 210, 190)
        for ((n, line) in kin.withIndex()) {
            if (n >= 7) { c.drawText("…", x, y, p); y += 24f; break }
            c.drawText(line, x, y, p); y += 24f
        }
        if (kin.isEmpty()) { c.drawText("Рідні: нікого", x, y, p); y += 24f }
        p.textSize = 28f
        p.color = Color.rgb(200, 200, 215)
        y += 14f
        row(c, p, x, y, "Завдання", PersonInfo.activityText(pp.activity[i].toInt())); y += 40f
        row(c, p, x, y, "Навіщо", PersonInfo.purposeText(sim, i)); y += 40f
        row(c, p, x, y, "Стан", PersonInfo.stateText(pp.state[i].toInt())); y += 40f
        val carry = if (pp.carryAmt[i] > 0) "${PersonInfo.resourceName(pp.carryKind[i].toInt())} x${pp.carryAmt[i]}" else "нічого"
        row(c, p, x, y, "Несе", carry); y += 40f
        row(c, p, x, y, "Риси", PersonInfo.traitList(sim, i)); y += 46f
        val nd = sim.pcfg.needs
        bar(c, p, x, y, "Ситість", (pp.food[i] / nd.foodMax.toFloat()).coerceIn(0f, 1f), Color.rgb(220, 90, 90), box.right - 24f); y += 36f
        bar(c, p, x, y, "Сили", (1f - pp.tired[i]).coerceIn(0f, 1f), Color.rgb(110, 160, 230), box.right - 24f); y += 52f
        p.color = Color.rgb(255, 230, 150)
        p.textSize = 28f
        c.drawText("Навички", x, y, p); y += 34f
        val curve = sim.curve
        for ((k, def) in sim.pcfg.skills.list.withIndex()) {
            val level = pp.skill(i, k)
            val step = curve.step(level)
            val inLevel = if (step > 0) pp.skillXp(i, k) - curve.at(level) else 0
            p.textAlign = Paint.Align.LEFT
            p.textSize = 26f
            p.color = Color.WHITE
            c.drawText(def.name, x, y, p)
            p.color = Color.rgb(255, 230, 150)
            c.drawText("Рівень $level", x + 300f, y, p)
            p.textAlign = Paint.Align.RIGHT
            p.textSize = 22f
            p.color = Color.rgb(170, 175, 190)
            c.drawText(if (step > 0) "$inLevel / $step" else "максимум", box.right - 24f, y, p)
            val bx = x; val bw = box.right - 24f - bx
            p.color = Color.argb(160, 60, 66, 80)
            c.drawRoundRect(bx, y + 8f, bx + bw, y + 22f, 7f, 7f, p)
            p.color = Color.rgb(120, 200, 120)
            val frac = if (step > 0) inLevel.toFloat() / step else 1f
            c.drawRoundRect(bx, y + 8f, bx + bw * frac.coerceIn(0f, 1f), y + 22f, 7f, 7f, p)
            y += 56f
        }
        p.textAlign = Paint.Align.LEFT
        p.color = Color.rgb(150, 150, 165)
        p.textSize = 22f
        c.drawText("Настрій і родовід: на наступних етапах", x, y, p)
    }

    /** The family tree (GAME_DESIGN 4.4): generations as rows, every node says who it is to the person; a tap opens that relative. */
    private fun drawTree(c: Canvas, p: Paint, sim: GameSim, i: Int) {
        val pp = sim.people
        if (treeFor != i || treeCount != sim.realCount || pp.dueAt[i] > 0.0) { tree = Kinship.tree(pp, sim.realCount, i) { sim.nameOf(it) }; treeFor = i; treeCount = sim.realCount }
        nodeRects.clear()
        val x0 = box.left + 20f
        p.textAlign = Paint.Align.LEFT
        p.color = Color.WHITE
        p.textSize = 34f
        c.drawText("Родовід: ${sim.nameOf(i)}", x0, box.top + 52f, p)
        val gap = 8f; val nw = 190f; val nh = 58f
        val perRow = maxOf(1, ((box.width() - 40f + gap) / (nw + gap)).toInt())
        var y = box.top + 90f
        for (row in tree) {
            if (y + nh > box.bottom - 10f) break
            p.textSize = 20f
            p.color = Color.rgb(150, 160, 180)
            val title = when {
                row.generation == 0 -> "Одне покоління"
                row.generation < 0 -> "Предки, ${-row.generation}-е покоління вгору"
                else -> "Нащадки, ${row.generation}-е покоління вниз"
            }
            c.drawText(title, x0, y, p)
            y += 8f
            var n = 0
            for (node in row.nodes) {
                if (n >= perRow * 2) break // two lines per generation; the rest is behind the card of a relative
                val cx = x0 + (n % perRow) * (nw + gap); val cy = y + (n / perRow) * (nh + gap)
                if (cy + nh > box.bottom - 10f) break
                val r = RectF(cx, cy, cx + nw, cy + nh)
                p.color = if (node.person == i) Color.argb(220, 90, 120, 70) else Color.argb(200, 60, 66, 90)
                c.drawRoundRect(r, 10f, 10f, p)
                val dead = pp.state[node.person].toInt() == S_DEAD
                p.textSize = 18f
                p.color = Color.rgb(255, 230, 150)
                c.drawText(node.label, cx + 10f, cy + 22f, p)
                p.textSize = 24f
                p.color = if (dead) Color.GRAY else Color.WHITE
                c.drawText(sim.nameOf(node.person) + if (dead) " †" else "", cx + 10f, cy + 48f, p)
                nodeRects.add(NodeRect(r, node.person))
                n++
            }
            val lines = (minOf(row.nodes.size, perRow * 2) + perRow - 1) / perRow
            y += lines * (nh + gap) + 24f
        }
    }

    private fun bar(c: Canvas, p: Paint, x: Float, y: Float, label: String, frac: Float, color: Int, right: Float) {
        p.textAlign = Paint.Align.LEFT
        p.textSize = 26f
        p.color = Color.rgb(150, 160, 180)
        c.drawText(label, x, y, p)
        val bx = x + 170f
        p.color = Color.argb(160, 60, 66, 80)
        c.drawRoundRect(bx, y - 18f, right, y + 2f, 8f, 8f, p)
        p.color = color
        c.drawRoundRect(bx, y - 18f, bx + (right - bx) * frac, y + 2f, 8f, 8f, p)
    }

    private fun row(c: Canvas, p: Paint, x: Float, y: Float, label: String, value: String) {
        p.textSize = 26f
        p.color = Color.rgb(150, 160, 180)
        c.drawText(label, x, y, p)
        p.color = Color.WHITE
        c.drawText(value, x + 170f, y, p)
    }
}
