package com.godhand.android

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import org.json.JSONArray
import org.json.JSONObject

/**
 * Піксель-арт атлас. Малюється при старті з sprites.json (прямокутники кольорів),
 * тому вигляд персонажів оновлюється контент-пакетом без нового APK.
 */
object Sprites {
    const val CELL = 16
    private const val COLS = 12
    private const val UNIT_CELLS = 96 // 2 напрями x 2 команди x 3 класи x 4 вигляди x 2 кадри

    @Volatile var atlas: Bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    @Volatile var src: Array<Rect> = emptyArray()

    fun index(face: Int, team: Int, kind: Int, variant: Int, frame: Int) =
        (((face * 2 + team) * 3 + kind) * 4 + variant) * 2 + frame

    fun houseIndex(team: Int) = UNIT_CELLS + team

    private class Pal(root: JSONObject) {
        val team = root.getJSONObject("palettes").getJSONArray("team")
        val skin = root.getJSONObject("palettes").getJSONArray("skin")
        val hair = root.getJSONObject("palettes").getJSONArray("hair")
        val named = root.getJSONObject("colors")
        fun color(token: String, team: Int, variant: Int): Int = when (token) {
            "team" -> Color.parseColor(this.team.getJSONArray(team).getString(0))
            "teamDark" -> Color.parseColor(this.team.getJSONArray(team).getString(1))
            "skin" -> Color.parseColor(skin.getString(variant))
            "hair" -> Color.parseColor(hair.getString(variant))
            else -> Color.parseColor(named.getString(token))
        }
    }

    fun build(root: JSONObject) {
        val pal = Pal(root)
        val outline = Color.parseColor(pal.named.getString("outline"))
        val classes = root.getJSONObject("classes")
        val names = arrayOf("knight", "archer", "mage")
        val cells = UNIT_CELLS + 2
        val rows = (cells + COLS - 1) / COLS
        val w = COLS * CELL
        val pixels = IntArray(w * rows * CELL)
        val cell = IntArray(CELL * CELL)

        fun put(idx: Int, mirror: Boolean) {
            val ox = (idx % COLS) * CELL
            val oy = (idx / COLS) * CELL
            for (y in 0 until CELL) for (x in 0 until CELL) {
                val sx = if (mirror) CELL - 1 - x else x
                pixels[(oy + y) * w + ox + x] = cell[y * CELL + sx]
            }
        }

        fun draw(parts: JSONArray, team: Int, variant: Int) {
            java.util.Arrays.fill(cell, 0)
            for (p in 0 until parts.length()) {
                val r = parts.getJSONArray(p)
                val c = pal.color(r.getString(0), team, variant)
                for (y in r.getInt(2) until r.getInt(2) + r.getInt(4))
                    for (x in r.getInt(1) until r.getInt(1) + r.getInt(3))
                        if (x in 0 until CELL && y in 0 until CELL) cell[y * CELL + x] = c
            }
            // контур навколо силуету
            val out = cell.copyOf()
            for (y in 0 until CELL) for (x in 0 until CELL) {
                if (cell[y * CELL + x] != 0) continue
                if ((x > 0 && cell[y * CELL + x - 1] != 0) || (x < CELL - 1 && cell[y * CELL + x + 1] != 0) ||
                    (y > 0 && cell[(y - 1) * CELL + x] != 0) || (y < CELL - 1 && cell[(y + 1) * CELL + x] != 0))
                    out[y * CELL + x] = outline
            }
            System.arraycopy(out, 0, cell, 0, cell.size)
        }

        for (face in 0..1) for (team in 0..1) for (kind in 0..2) for (variant in 0..3) {
            val frames = classes.getJSONObject(names[kind]).let { if (it.has("frames")) it.getJSONArray("frames") else null }
                ?: classes.getJSONArray(names[kind])
            for (f in 0..1) {
                draw(frames.getJSONArray(f), team, variant)
                put(index(face, team, kind, variant, f), face == 1)
            }
        }
        for (team in 0..1) {
            draw(root.getJSONArray("house"), team, 0)
            put(houseIndex(team), false)
        }
        val bmp = Bitmap.createBitmap(w, rows * CELL, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, w, 0, 0, w, rows * CELL)
        src = Array(cells) { Rect((it % COLS) * CELL, (it / COLS) * CELL, (it % COLS) * CELL + CELL, (it / COLS) * CELL + CELL) }
        atlas = bmp
    }
}
