package com.godhand.android.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.godhand.android.game.*

/** Speed buttons, menu and stock buttons, two key counters, goal line. Everything long (all resources, people) lives in windows. */
class Hud {
    companion object { const val DBG_X20 = 1; const val DBG_X50 = 2; const val DBG_MORNING = 3 }

    private val speedRects = Array(4) { RectF() }
    private val menuRect = RectF()
    private val stockRect = RectF()
    private val meteorRect = RectF()
    private val stressRect = RectF()
    private val clearStressRect = RectF()
    private val debugRects = Array(3) { RectF() }
    var meteorArmed = false
    private val speeds = intArrayOf(0, 1, 2, 5)
    private val labels = arrayOf("II", "x1", "x2", "x5")

    fun layout(w: Int, h: Int) {
        for (i in 0 until 4) speedRects[i].set(w - 16f - (4 - i) * 112f + 8f, 16f, w - 16f - (4 - i) * 112f + 112f, 86f)
        menuRect.set(16f, 124f, 176f, 190f)
        stockRect.set(16f, 202f, 176f, 268f)
        meteorRect.set(w - 336f, h - 96f, w - 16f, h - 16f)
        stressRect.set(w - 336f, 96f, w - 176f, 156f)
        clearStressRect.set(w - 168f, 96f, w - 16f, 156f)
        for (i in 0 until 3) debugRects[i].set(w - 336f + i * 108f, 164f, w - 336f + i * 108f + 104f, 224f)
    }

    fun draw(c: Canvas, p: Paint, speed: Int) {
        for (i in 0 until 4) UiStyle.button(c, p, speedRects[i], labels[i], active = speeds[i] == speed)
        UiStyle.button(c, p, menuRect, "Меню")
        UiStyle.button(c, p, stockRect, "Склад")
    }

    /** New speed if a speed button was hit, else -1. */
    fun hitSpeed(x: Float, y: Float): Int {
        for (i in 0 until 4) if (speedRects[i].contains(x, y)) return speeds[i]
        return -1
    }

    fun hitMenu(x: Float, y: Float) = menuRect.contains(x, y)
    fun hitStock(x: Float, y: Float) = stockRect.contains(x, y)
    fun hitMeteor(x: Float, y: Float) = meteorRect.contains(x, y)
    fun hitStress(x: Float, y: Float) = stressRect.contains(x, y)
    fun hitClearStress(x: Float, y: Float) = clearStressRect.contains(x, y)

    /** Debug panel (time): DBG_X20, DBG_X50, DBG_MORNING, or 0 when none was hit. */
    fun hitDebug(x: Float, y: Float): Int {
        for (i in 0 until 3) if (debugRects[i].contains(x, y)) return i + 1
        return 0
    }

    fun drawTools(c: Canvas, p: Paint, dummies: Int, speed: Int, skipping: Boolean) {
        UiStyle.button(c, p, debugRects[0], "x20", active = speed == 20, size = 22f)
        UiStyle.button(c, p, debugRects[1], "x50", active = speed == 50, size = 22f)
        UiStyle.button(c, p, debugRects[2], "До ранку", active = skipping, size = 22f)
        UiStyle.button(c, p, meteorRect, "Метеорит", active = meteorArmed, size = 32f)
        UiStyle.button(c, p, stressRect, "+1000 ходоків", size = 22f)
        UiStyle.button(c, p, clearStressRect, if (dummies > 0) "Прибрати $dummies" else "Прибрати", size = 22f)
    }

    /** Wood and stone counters, top left. */
    fun drawCounters(c: Canvas, p: Paint, sim: GameSim) {
        UiStyle.panel(c, p, 16f, 50f, 640f, 112f)
        p.textAlign = Paint.Align.LEFT
        p.textSize = 30f
        p.color = Color.rgb(222, 170, 100)
        c.drawText("Дерево ${sim.stock[KIND_WOOD]}", 30f, 91f, p)
        p.color = Color.rgb(200, 200, 210)
        c.drawText("Камінь ${sim.stock[KIND_STONE]}", 230f, 91f, p)
        p.color = if (sim.stock[KIND_FOOD] > 0) Color.rgb(240, 120, 130) else Color.rgb(255, 80, 80)
        c.drawText("Їжа ${sim.stock[KIND_FOOD]}", 450f, 91f, p)
    }

    /** The world calendar: "День 12 · 14:05". */
    fun drawClock(c: Canvas, p: Paint, sim: GameSim) {
        val text = sim.calendar.label(sim.worldSeconds)
        UiStyle.panel(c, p, 190f, 202f, 190f + 40f + text.length * 17f, 268f)
        p.textAlign = Paint.Align.LEFT
        p.textSize = 30f
        p.color = Color.rgb(255, 235, 170)
        c.drawText(text, 210f, 245f, p)
        if (sim.familyOn) {
            // people (children in brackets, then unborn ones), and beds: used (unborn children keep a place) of all
            val kids = sim.childCount(); val preg = sim.pregnantCount()
            val fam = "Люди ${sim.aliveCount()}" + (if (kids > 0) " (діти $kids)" else "") + (if (preg > 0) " +$preg" else "") +
                " · Житло ${sim.housingUsed()}/${sim.housingCapacity()}"
            val left = 190f + 40f + text.length * 17f + 14f
            UiStyle.panel(c, p, left, 202f, left + 40f + fam.length * 15f, 268f)
            p.textSize = 28f
            p.color = Color.rgb(190, 230, 190)
            c.drawText(fam, left + 20f, 245f, p)
        }
    }

    // ---- goals and toasts ----
    private var toast: String? = null
    private var toastLeft = 0f

    fun showToast(text: String) { toast = text; toastLeft = 4f }
    fun tick(dt: Float) { if (toastLeft > 0f) { toastLeft -= dt; if (toastLeft <= 0f) toast = null } }

    /** Text of the current goal, from the sim state. */
    fun goalText(sim: GameSim): String {
        val b = sim.buildings
        val bc = sim.bcfg
        val camp = bc.index("campfire"); val hut = bc.index("hut")
        fun pct(i: Int) = (b.progress[i] / b.work[i].coerceAtLeast(0.01f) * 100f).toInt().coerceIn(0, 100)
        val campDone = b.find(camp, true) >= 0
        val hutDone = b.find(hut, true) >= 0
        if (sim.stage1Done && campDone && hutDone) {
            val goal = sim.pcfg.needs.goalDays
            return if (!sim.needsOn) "Етап 1 завершено"
            else if (sim.survivedGoal) "Ціль виконано: ви вижили $goal днів. Живіть далі"
            else "Вижити $goal днів: день ${minOf(sim.day, goal)} з $goal"
        }
        if (!campDone) {
            val site = b.find(camp)
            return if (site >= 0) "1. Розпалити вогнище: будівництво ${pct(site)}%"
            else "1. Розпалити вогнище: дерево ${sim.stock[KIND_WOOD]}/${bc.types[camp].wood}"
        }
        val site = b.find(hut)
        return if (site >= 0 && !hutDone) "2. Збудувати хатину: будівництво ${pct(site)}%"
        else "2. Збудувати хатину: дерево ${sim.stock[KIND_WOOD]}/${bc.types[hut].wood}, камінь ${sim.stock[KIND_STONE]}/${bc.types[hut].stone}"
    }

    /** One line per survivor: what they do and how hungry and rested they are. */
    fun drawPeople(c: Canvas, p: Paint, sim: GameSim) {
        val n = minOf(sim.realCount, 4)
        if (n == 0) return
        UiStyle.panel(c, p, 16f, 280f, 760f, 280f + 14f + n * 42f)
        p.textAlign = Paint.Align.LEFT
        p.textSize = 26f
        for (i in 0 until n) {
            val y = 280f + 44f + i * 42f
            val dead = sim.people.state[i].toInt() == S_DEAD
            p.color = if (dead) Color.GRAY else Color.WHITE
            val act = PersonInfo.activityText(sim.people.activity[i].toInt())
            val food = (sim.people.food[i] / sim.pcfg.needs.foodMax.toFloat() * 100f).toInt().coerceIn(0, 100)
            val rest = ((1f - sim.people.tired[i]) * 100f).toInt().coerceIn(0, 100)
            c.drawText("${sim.nameOf(i)}: $act" + if (dead) "" else " · ситість $food% · сили $rest%", 30f, y, p)
        }
    }

    /** "Why is nothing built": the planner rules that hold now, each with what it builds, why, and where it stands. */
    fun drawPlan(c: Canvas, p: Paint, sim: GameSim) {
        val lines = sim.planLines
        if (lines.isEmpty()) return
        val n = minOf(lines.size, 4)
        val top = 280f + 14f + minOf(sim.realCount, 4) * 42f + 14f
        UiStyle.panel(c, p, 16f, top, 900f, top + 20f + n * 38f)
        p.textAlign = Paint.Align.LEFT
        p.textSize = 24f
        for (i in 0 until n) {
            val l = lines[i]
            val name = PersonInfo.buildingName(l.rule.build)
            p.color = if (l.status.startsWith("бракує") || l.status.startsWith("немає") || l.status.startsWith("чекає")) Color.rgb(255, 170, 120) else Color.rgb(190, 230, 190)
            c.drawText("$name: ${l.rule.reason}. ${l.status}", 30f, top + 34f + i * 38f, p)
        }
    }

    fun drawGoals(c: Canvas, p: Paint, sim: GameSim, w: Int) {
        val text = goalText(sim)
        UiStyle.panel(c, p, 190f, 124f, 190f + 30f + text.length * 15.5f, 190f)
        p.textAlign = Paint.Align.LEFT
        p.textSize = 28f
        p.color = Color.rgb(255, 230, 150)
        c.drawText(text, 206f, 168f, p)
        val t = toast ?: return
        val tw = 60f + t.length * 17f
        UiStyle.panel(c, p, w / 2f - tw / 2f, 300f, w / 2f + tw / 2f, 370f)
        p.textAlign = Paint.Align.CENTER
        p.textSize = 34f
        p.color = Color.WHITE
        c.drawText(t, w / 2f, 345f, p)
    }
}
