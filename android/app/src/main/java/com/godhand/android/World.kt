package com.godhand.android

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

const val WORLD_W = 3200f
const val WORLD_H = 2000f
const val MAX_UNITS = 12000
const val MAX_HOUSES = 64
const val MAX_PROJ = 1024   // жорсткий ліміт стріл і магії
const val MAX_SPARKS = 512  // жорсткий ліміт іскор
const val MAX_BLASTS = 8    // жорсткий ліміт вибухів

const val KNIGHT = 0
const val ARCHER = 1
const val MAGE = 2

/**
 * Шість характеристик: HP, мана, фіз. атака, маг. атака, фіз. захист, маг. захист.
 * Значення беруться з units.json (контент-пакет), тут лише значення за замовчуванням.
 */
object Stats {
    val HP = floatArrayOf(120f, 60f, 50f)
    val MANA = floatArrayOf(30f, 30f, 60f)
    val PATK = floatArrayOf(14f, 12f, 3f)
    val MATK = floatArrayOf(0f, 0f, 20f)
    val PDEF = floatArrayOf(10f, 3f, 2f)
    val MDEF = floatArrayOf(3f, 3f, 10f)
    val SPEED = floatArrayOf(38f, 42f, 34f)
    val RANGE = floatArrayOf(16f, 150f, 120f)
    val COOLDOWN = floatArrayOf(0.8f, 1.2f, 1.5f)
    val REGEN = floatArrayOf(3f, 3f, 6f)
    val WEIGHT = floatArrayOf(0.45f, 0.35f, 0.20f)
    @JvmField var SPELL_COST = 8f
    @JvmField var POWER_COST = 25f
    @JvmField var POWER_MUL = 1.7f
    @JvmField var HOUSE_HP = 500f
    @JvmField var HOUSE_SPAWN = 2.5f

    fun load(o: org.json.JSONObject) {
        val names = arrayOf("knight", "archer", "mage")
        val cls = o.getJSONObject("classes")
        for (k in 0..2) {
            val c = cls.getJSONObject(names[k])
            HP[k] = c.getDouble("hp").toFloat(); MANA[k] = c.getDouble("mana").toFloat()
            PATK[k] = c.getDouble("patk").toFloat(); MATK[k] = c.getDouble("matk").toFloat()
            PDEF[k] = c.getDouble("pdef").toFloat(); MDEF[k] = c.getDouble("mdef").toFloat()
            SPEED[k] = c.getDouble("speed").toFloat(); RANGE[k] = c.getDouble("range").toFloat()
            COOLDOWN[k] = c.getDouble("cooldown").toFloat(); REGEN[k] = c.getDouble("regen").toFloat()
            WEIGHT[k] = c.getDouble("weight").toFloat()
        }
        SPELL_COST = o.getJSONObject("spell").getDouble("cost").toFloat()
        POWER_COST = o.getJSONObject("power").getDouble("cost").toFloat()
        POWER_MUL = o.getJSONObject("power").getDouble("mul").toFloat()
        HOUSE_HP = o.getJSONObject("house").getDouble("hp").toFloat()
        HOUSE_SPAWN = o.getJSONObject("house").getDouble("spawn").toFloat()
    }
}

/**
 * Симуляція без Android-коду. Дані лежать у масивах (SoA), нічого не створюється в кадрі,
 * цілі шукаються через просту сітку, тому тримає 10 000+ юнітів.
 */
class World {
    // ---- юніти ----
    val ux = FloatArray(MAX_UNITS)
    val uy = FloatArray(MAX_UNITS)
    val uhp = FloatArray(MAX_UNITS)
    val umana = FloatArray(MAX_UNITS)
    val umul = FloatArray(MAX_UNITS)
    val ucd = FloatArray(MAX_UNITS)
    val uatk = FloatArray(MAX_UNITS)   // таймер кадру атаки
    val uphase = FloatArray(MAX_UNITS)
    val ukind = IntArray(MAX_UNITS)
    val uteam = IntArray(MAX_UNITS)
    val uvar = IntArray(MAX_UNITS)
    val uface = IntArray(MAX_UNITS)
    val ugen = IntArray(MAX_UNITS)
    val utgt = IntArray(MAX_UNITS)
    val utgtGen = IntArray(MAX_UNITS)
    val uhTgt = IntArray(MAX_UNITS)
    val ualive = BooleanArray(MAX_UNITS)
    val umoving = BooleanArray(MAX_UNITS)
    var hi = 0
    private val free = IntArray(MAX_UNITS)
    private var freeCount = 0
    val count = IntArray(2)

    // ---- доми ----
    val hX = FloatArray(MAX_HOUSES)
    val hY = FloatArray(MAX_HOUSES)
    val hHp = FloatArray(MAX_HOUSES)
    val hTimer = FloatArray(MAX_HOUSES)
    val hTeam = IntArray(MAX_HOUSES)
    val hAlive = BooleanArray(MAX_HOUSES)

    // ---- снаряди ----
    val pAlive = BooleanArray(MAX_PROJ)
    val pMagic = BooleanArray(MAX_PROJ)
    val pSx = FloatArray(MAX_PROJ)
    val pSy = FloatArray(MAX_PROJ)
    val pTx = FloatArray(MAX_PROJ)
    val pTy = FloatArray(MAX_PROJ)
    val pT = FloatArray(MAX_PROJ)
    val pDur = FloatArray(MAX_PROJ)
    val pAtk = FloatArray(MAX_PROJ)
    val pTgt = IntArray(MAX_PROJ)
    val pGen = IntArray(MAX_PROJ)
    private var projCursor = 0

    // ---- іскри ----
    val sX = FloatArray(MAX_SPARKS)
    val sY = FloatArray(MAX_SPARKS)
    val sVx = FloatArray(MAX_SPARKS)
    val sVy = FloatArray(MAX_SPARKS)
    val sLife = FloatArray(MAX_SPARKS)
    val sCol = IntArray(MAX_SPARKS)
    private var sparkCursor = 0

    // ---- вибухи метеорита ----
    val bX = FloatArray(MAX_BLASTS)
    val bY = FloatArray(MAX_BLASTS)
    val bAge = FloatArray(MAX_BLASTS)
    val bAlive = BooleanArray(MAX_BLASTS)

    // ---- сітка пошуку (окрема для кожної команди) ----
    private val cell = 48f
    private val gw = 67
    private val gh = 42
    private val gn = gw * gh
    private val gStart = Array(2) { IntArray(gn + 1) }
    private val gItems = Array(2) { IntArray(MAX_UNITS) }
    private val fillPos = Array(2) { IntArray(gn) }
    private val cellOf = IntArray(MAX_UNITS)
    private val cenX = FloatArray(2)
    private val cenY = FloatArray(2)
    private var bestIdx = -1
    private var bestD2 = 0f
    private var frame = 0
    private var seed = 2463534242L.toInt()

    private fun rnd(): Float {
        seed = seed xor (seed shl 13)
        seed = seed xor (seed ushr 17)
        seed = seed xor (seed shl 5)
        return (seed ushr 8) * (1f / 16777216f)
    }

    // ================= дії гравця =================

    fun addHouse(x: Float, y: Float, team: Int) {
        for (h in 0 until MAX_HOUSES) if (!hAlive[h]) {
            hAlive[h] = true
            hX[h] = x.coerceIn(0f, WORLD_W); hY[h] = y.coerceIn(0f, WORLD_H)
            hTeam[h] = team; hHp[h] = Stats.HOUSE_HP; hTimer[h] = 1f
            return
        }
    }

    fun meteor(x: Float, y: Float) {
        for (b in 0 until MAX_BLASTS) if (!bAlive[b]) {
            bAlive[b] = true; bX[b] = x; bY[b] = y; bAge[b] = 0f
            break
        }
        val r = 130f
        for (i in 0 until hi) {
            if (!ualive[i]) continue
            val dx = ux[i] - x; val dy = uy[i] - y
            val d2 = dx * dx + dy * dy
            if (d2 < r * r) dealUnit(i, 260f * (1f - 0.6f * sqrt(d2) / r), true)
        }
        for (h in 0 until MAX_HOUSES) if (hAlive[h]) {
            val dx = hX[h] - x; val dy = hY[h] - y
            if (dx * dx + dy * dy < r * r) dealHouse(h, 300f)
        }
    }

    /** Висадити n юнітів команди в її половині карти. */
    fun spawnArmy(team: Int, n: Int) {
        val x0 = if (team == 0) 200f else 2200f
        repeat(n) {
            spawnUnit(team, randomKind(), x0 + rnd() * 800f, 200f + rnd() * 1600f)
        }
    }

    fun clear() {
        java.util.Arrays.fill(ualive, false)
        hi = 0; freeCount = 0
        java.util.Arrays.fill(hAlive, false)
        java.util.Arrays.fill(pAlive, false)
        java.util.Arrays.fill(sLife, 0f)
        java.util.Arrays.fill(bAlive, false)
        count[0] = 0; count[1] = 0
    }

    private fun randomKind(): Int {
        val r = rnd() * (Stats.WEIGHT[0] + Stats.WEIGHT[1] + Stats.WEIGHT[2])
        return if (r < Stats.WEIGHT[0]) KNIGHT else if (r < Stats.WEIGHT[0] + Stats.WEIGHT[1]) ARCHER else MAGE
    }

    fun spawnUnit(team: Int, kind: Int, x: Float, y: Float): Int {
        val i = if (freeCount > 0) free[--freeCount] else if (hi < MAX_UNITS) hi++ else return -1
        ualive[i] = true
        ux[i] = x.coerceIn(0f, WORLD_W); uy[i] = y.coerceIn(0f, WORLD_H)
        ukind[i] = kind; uteam[i] = team; uvar[i] = (rnd() * 4f).toInt().coerceAtMost(3)
        umul[i] = 0.9f + rnd() * 0.2f
        uhp[i] = Stats.HP[kind] * umul[i]
        umana[i] = Stats.MANA[kind] * rnd()
        ucd[i] = rnd(); uatk[i] = 0f; uphase[i] = rnd() * 6f
        uface[i] = if (team == 0) 0 else 1
        utgt[i] = -1; uhTgt[i] = -1; umoving[i] = false
        return i
    }

    // ================= шкода =================

    private fun dealUnit(t: Int, atk: Float, magic: Boolean) {
        val def = if (magic) Stats.MDEF[ukind[t]] else Stats.PDEF[ukind[t]]
        uhp[t] -= atk * 20f / (20f + def)
        spark(ux[t], uy[t] - 6f, if (magic) 1 else 0, 2)
        if (uhp[t] <= 0f) {
            ualive[t] = false
            ugen[t]++
            free[freeCount++] = t
            spark(ux[t], uy[t] - 6f, 2, 3)
        }
    }

    private fun dealHouse(h: Int, atk: Float) {
        hHp[h] -= atk
        spark(hX[h], hY[h] - 6f, 0, 1)
        if (hHp[h] <= 0f) {
            hAlive[h] = false
            spark(hX[h], hY[h], 2, 8)
        }
    }

    private fun spark(x: Float, y: Float, col: Int, n: Int) {
        var left = n
        var tries = 0
        while (left > 0 && tries < MAX_SPARKS) {
            val s = sparkCursor
            sparkCursor = (sparkCursor + 1) % MAX_SPARKS
            tries++
            if (sLife[s] > 0f) continue // зайнято: нові іскри просто не створюються
            sLife[s] = 0.35f + rnd() * 0.25f
            sX[s] = x; sY[s] = y
            sVx[s] = (rnd() - 0.5f) * 70f; sVy[s] = -rnd() * 60f
            sCol[s] = col
            left--
        }
    }

    private fun fire(i: Int, tx: Float, ty: Float, tgtCode: Int, atk: Float, magic: Boolean) {
        for (n in 0 until MAX_PROJ) {
            val p = (projCursor + n) % MAX_PROJ
            if (pAlive[p]) continue
            projCursor = (p + 1) % MAX_PROJ
            pAlive[p] = true; pMagic[p] = magic
            pSx[p] = ux[i]; pSy[p] = uy[i] - 8f; pTx[p] = tx; pTy[p] = ty
            val dx = tx - pSx[p]; val dy = ty - pSy[p]
            pDur[p] = max(0.08f, sqrt(dx * dx + dy * dy) / (if (magic) 200f else 280f))
            pT[p] = 0f; pAtk[p] = atk; pTgt[p] = tgtCode
            pGen[p] = if (tgtCode >= 0) ugen[tgtCode] else 0
            return
        }
        applyHit(tgtCode, ugen.getOrElse(tgtCode.coerceAtLeast(0)) { 0 }, atk, magic) // пул повний: без візуалу
    }

    private fun applyHit(code: Int, gen: Int, atk: Float, magic: Boolean) {
        if (code >= 0) {
            if (ualive[code] && ugen[code] == gen) dealUnit(code, atk, magic)
        } else {
            val h = -code - 2
            if (hAlive[h]) dealHouse(h, atk)
        }
    }

    // ================= пошук цілей =================

    private fun scanCell(e: Int, c: Int, x: Float, y: Float) {
        val s = gStart[e]; val items = gItems[e]
        for (p in s[c] until s[c + 1]) {
            val j = items[p]
            val dx = ux[j] - x; val dy = uy[j] - y
            val d2 = dx * dx + dy * dy
            if (d2 < bestD2) { bestD2 = d2; bestIdx = j }
        }
    }

    private fun findEnemy(i: Int, vision: Float): Int {
        val e = 1 - uteam[i]
        if (count[e] == 0) return -1
        val x = ux[i]; val y = uy[i]
        val cx = (x / cell).toInt().coerceIn(0, gw - 1)
        val cy = (y / cell).toInt().coerceIn(0, gh - 1)
        bestIdx = -1; bestD2 = vision * vision
        val maxR = (vision / cell).toInt() + 1
        var k = 0
        while (k <= maxR) {
            if (bestIdx >= 0) {
                val lim = (k - 1) * cell
                if (lim > 0f && lim * lim > bestD2) break
            }
            val y0 = cy - k; val y1 = cy + k; val x0 = cx - k; val x1 = cx + k
            for (yy in max(y0, 0)..min(y1, gh - 1)) {
                if (yy == y0 || yy == y1) {
                    for (xx in max(x0, 0)..min(x1, gw - 1)) scanCell(e, yy * gw + xx, x, y)
                } else {
                    if (x0 >= 0) scanCell(e, yy * gw + x0, x, y)
                    if (x1 < gw) scanCell(e, yy * gw + x1, x, y)
                }
            }
            k++
        }
        return bestIdx
    }

    private fun nearestEnemyHouse(i: Int): Int {
        var best = -1
        var bd = Float.MAX_VALUE
        for (h in 0 until MAX_HOUSES) {
            if (!hAlive[h] || hTeam[h] == uteam[i]) continue
            val dx = hX[h] - ux[i]; val dy = hY[h] - uy[i]
            val d2 = dx * dx + dy * dy
            if (d2 < bd) { bd = d2; best = h }
        }
        return best
    }

    private fun rebuildGrid() {
        for (t in 0..1) { java.util.Arrays.fill(gStart[t], 0); cenX[t] = 0f; cenY[t] = 0f; count[t] = 0 }
        for (i in 0 until hi) {
            if (!ualive[i]) continue
            val t = uteam[i]
            val c = (uy[i] / cell).toInt().coerceIn(0, gh - 1) * gw + (ux[i] / cell).toInt().coerceIn(0, gw - 1)
            cellOf[i] = c
            gStart[t][c + 1]++
            count[t]++; cenX[t] += ux[i]; cenY[t] += uy[i]
        }
        for (t in 0..1) {
            val s = gStart[t]
            for (c in 0 until gn) s[c + 1] += s[c]
            System.arraycopy(s, 0, fillPos[t], 0, gn)
            if (count[t] > 0) { cenX[t] /= count[t].toFloat(); cenY[t] /= count[t].toFloat() }
        }
        for (i in 0 until hi) {
            if (!ualive[i]) continue
            val t = uteam[i]
            gItems[t][fillPos[t][cellOf[i]]++] = i
        }
    }

    // ================= крок симуляції =================

    fun update(dt: Float) {
        frame++
        rebuildGrid()
        for (h in 0 until MAX_HOUSES) if (hAlive[h]) {
            hTimer[h] -= dt
            if (hTimer[h] <= 0f) {
                hTimer[h] = Stats.HOUSE_SPAWN
                spawnUnit(hTeam[h], randomKind(), hX[h] + rnd() * 20f - 10f, hY[h] + 16f)
            }
        }
        var queries = 0
        for (i in 0 until hi) {
            if (!ualive[i]) continue
            val k = ukind[i]; val team = uteam[i]
            umana[i] = min(Stats.MANA[k], umana[i] + Stats.REGEN[k] * dt)
            ucd[i] -= dt; uatk[i] -= dt

            var t = utgt[i]
            var valid = t >= 0 && ualive[t] && ugen[t] == utgtGen[i]
            val slot = if (valid) (i + frame) % 12 == 0 else (i + frame) % 4 == 0
            if (slot && queries < 1200) {
                queries++
                t = findEnemy(i, 320f)
                if (t >= 0) { utgt[i] = t; utgtGen[i] = ugen[t]; valid = true }
                else { utgt[i] = -1; valid = false; uhTgt[i] = nearestEnemyHouse(i) }
            }

            var tx = ux[i]; var ty = uy[i]
            var house = -1
            var extra = 0f
            if (valid) { tx = ux[t]; ty = uy[t] }
            else {
                val h = uhTgt[i]
                if (h >= 0 && hAlive[h]) { tx = hX[h]; ty = hY[h]; house = h; extra = 14f }
                else if (count[1 - team] > 0) { tx = cenX[1 - team]; ty = cenY[1 - team] }
            }
            val dx = tx - ux[i]; val dy = ty - uy[i]
            val d = sqrt(dx * dx + dy * dy)
            var moving = false
            if (abs(dx) > 1f) uface[i] = if (dx > 0f) 0 else 1
            if ((valid || house >= 0) && d <= Stats.RANGE[k] + extra) {
                if (ucd[i] <= 0f) attack(i, k, if (valid) t else -house - 2, tx, ty)
            } else if (d > 1f) {
                val sp = Stats.SPEED[k] * umul[i] * dt / d
                ux[i] += dx * sp; uy[i] += dy * sp
                uphase[i] += dt * 9f
                moving = true
            }
            umoving[i] = moving

            // м'яке відштовхування своїх (через кадр, подвійною силою)
            if (((i + frame) and 1) == 0) {
                val s = gStart[team]; val items = gItems[team]
                val cx = (ux[i] / cell).toInt().coerceIn(0, gw - 1)
                val cy = (uy[i] / cell).toInt().coerceIn(0, gh - 1)
                var px = 0f; var py = 0f
                for (yy in max(cy - 1, 0)..min(cy + 1, gh - 1)) {
                    for (xx in max(cx - 1, 0)..min(cx + 1, gw - 1)) {
                        val c = yy * gw + xx
                        for (p in s[c] until s[c + 1]) {
                            val j = items[p]
                            if (j == i) continue
                            val ex = ux[i] - ux[j]; val ey = uy[i] - uy[j]
                            val e2 = ex * ex + ey * ey
                            if (e2 < 100f) {
                                if (e2 < 0.01f) { px += rnd() - 0.5f; py += rnd() - 0.5f }
                                else { val e = sqrt(e2); val f = (10f - e) / 10f / e; px += ex * f; py += ey * f }
                            }
                        }
                    }
                }
                ux[i] = (ux[i] + px * 120f * dt).coerceIn(0f, WORLD_W)
                uy[i] = (uy[i] + py * 120f * dt).coerceIn(0f, WORLD_H)
            }
        }

        for (p in 0 until MAX_PROJ) if (pAlive[p]) {
            pT[p] += dt
            if (pT[p] >= pDur[p]) {
                pAlive[p] = false
                applyHit(pTgt[p], pGen[p], pAtk[p], pMagic[p])
            }
        }
        for (s in 0 until MAX_SPARKS) if (sLife[s] > 0f) {
            sLife[s] -= dt
            sVy[s] += 220f * dt
            sX[s] += sVx[s] * dt; sY[s] += sVy[s] * dt
        }
        for (b in 0 until MAX_BLASTS) if (bAlive[b]) {
            bAge[b] += dt
            if (bAge[b] > 0.6f) bAlive[b] = false
        }
        for (h in 0 until MAX_HOUSES) if (hAlive[h] && hHp[h] <= 0f) hAlive[h] = false
    }

    private fun attack(i: Int, k: Int, tgtCode: Int, tx: Float, ty: Float) {
        val mul = umul[i]
        var atk = Stats.PATK[k] * mul
        var magic = false
        if (k == MAGE) {
            if (umana[i] >= Stats.SPELL_COST) {
                magic = true; atk = Stats.MATK[k] * mul; umana[i] -= Stats.SPELL_COST
            } // без мани: слабкий фізичний постріл
        }
        if (umana[i] >= Stats.POWER_COST) { atk *= Stats.POWER_MUL; umana[i] -= Stats.POWER_COST }
        ucd[i] = Stats.COOLDOWN[k] * (0.85f + 0.3f * rnd())
        uatk[i] = 0.18f
        if (k == KNIGHT) {
            if (tgtCode >= 0) dealUnit(tgtCode, atk, false) else dealHouse(-tgtCode - 2, atk)
        } else {
            fire(i, tx, ty - 6f, tgtCode, atk, magic)
        }
    }
}
