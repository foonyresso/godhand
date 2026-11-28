package com.godhand.android

import kotlin.math.hypot
import kotlin.math.max
import kotlin.random.Random

/** Симуляція без жодного Android-коду: можна тестувати окремо. */
const val WORLD_W = 1600f
const val WORLD_H = 1000f

class Unit(var x: Float, var y: Float, val team: Int) {
    var hp = 30f
    var cooldown = 0f
    val alive get() = hp > 0f
}

class House(val x: Float, val y: Float, val team: Int) {
    var timer = 2f
}

class Blast(val x: Float, val y: Float) {
    var age = 0f
}

class World {
    val units = ArrayList<Unit>()
    val houses = ArrayList<House>()
    val blasts = ArrayList<Blast>()
    private val rnd = Random(1)

    fun addHouse(x: Float, y: Float, team: Int) {
        houses += House(x.coerceIn(0f, WORLD_W), y.coerceIn(0f, WORLD_H), team)
    }

    fun meteor(x: Float, y: Float) {
        blasts += Blast(x, y)
        for (u in units) {
            val d = hypot(u.x - x, u.y - y)
            if (d < 90f) u.hp -= 60f * (1f - d / 90f) + 20f
        }
        houses.removeAll { hypot(it.x - x, it.y - y) < 60f }
    }

    fun clear() { units.clear(); houses.clear(); blasts.clear() }

    fun update(dt: Float) {
        for (h in houses) {
            h.timer -= dt
            if (h.timer <= 0f) {
                h.timer = 4f
                units += Unit(h.x + rnd.nextFloat() * 20 - 10, h.y + 20f, h.team)
            }
        }
        for (u in units) step(u, dt)
        units.removeAll { !it.alive }
        blasts.forEach { it.age += dt }
        blasts.removeAll { it.age > 0.6f }
    }

    private fun step(u: Unit, dt: Float) {
        u.cooldown = max(0f, u.cooldown - dt)
        var best: Unit? = null
        var bestD = 250f
        for (o in units) {
            if (o.team == u.team || !o.alive) continue
            val d = hypot(o.x - u.x, o.y - u.y)
            if (d < bestD) { bestD = d; best = o }
        }
        if (best != null) {
            if (bestD < 14f) {
                if (u.cooldown <= 0f) { best.hp -= 8f; u.cooldown = 0.7f }
            } else moveTo(u, best.x, best.y, dt)
            return
        }
        val h = houses.filter { it.team != u.team }
            .minByOrNull { hypot(it.x - u.x, it.y - u.y) } ?: return
        if (hypot(h.x - u.x, h.y - u.y) < 16f) houses.remove(h) else moveTo(u, h.x, h.y, dt)
    }

    private fun moveTo(u: Unit, tx: Float, ty: Float, dt: Float) {
        val dx = tx - u.x
        val dy = ty - u.y
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        u.x = (u.x + dx / len * 45f * dt).coerceIn(0f, WORLD_W)
        u.y = (u.y + dy / len * 45f * dt).coerceIn(0f, WORLD_H)
    }
}
