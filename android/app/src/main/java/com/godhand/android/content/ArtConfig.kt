package com.godhand.android.content

import org.json.JSONArray
import org.json.JSONObject

const val CELL = 16 // pixels per atlas cell = per ground tile

/** A ground tile: base colour plus a few pixel variants, all baked to 16 x 16 ARGB. */
class TileArt(val id: String, val variants: List<IntArray>)

/** A sprite of w x h cells with one or more frames, baked to ARGB (0 = transparent). */
class SpriteArt(val id: String, val wCells: Int, val hCells: Int, val frames: List<IntArray>) {
    val wPx get() = wCells * CELL
    val hPx get() = hCells * CELL
}

const val PERSON_FRAMES = 5 // idle, walk 0, walk 1, work 0, work 1

/** People: 2 sexes x skin x hair variants x 5 frames, 16 x 16 ARGB, facing right. Index: see [index]. */
class PeopleArt(val skinCount: Int, val hairCount: Int, val frames: List<IntArray>) {
    val variantCount get() = skinCount * hairCount
    fun index(sex: Int, skin: Int, hair: Int, frame: Int) = ((sex * skinCount + skin) * hairCount + hair) * PERSON_FRAMES + frame
}

/** art_world.json: sprite recipes in the same rectangle-list format as sprites.json, baked at load. */
class ArtConfig(val tiles: Map<String, TileArt>, val sprites: Map<String, SpriteArt>, val people: PeopleArt) {
    companion object {
        const val FILE = "art_world.json"

        fun parse(text: String, groundIds: List<String>): ArtConfig {
            val v = Jv(FILE)
            val root = try { JSONObject(text) } catch (e: Exception) { v.fail("not valid JSON") }
            if (v.int(root, "tile") != CELL) v.fail("tile must be $CELL")
            val to = v.obj(root, "tiles")
            val tiles = HashMap<String, TileArt>()
            for (id in groundIds) {
                val t = v.obj(to, id)
                val base = v.color(v.str(t, "base"))
                val va = v.arr(t, "variants")
                if (va.length() == 0 || va.length() > 16) v.fail("tile '$id' needs 1..16 variants")
                tiles[id] = TileArt(id, (0 until va.length()).map { i ->
                    val px = IntArray(CELL * CELL) { base }
                    rects(v, va.opt(i) as? JSONArray ?: v.fail("variant is not an array"), px, CELL, CELL)
                    px
                })
            }
            val sprites = HashMap<String, SpriteArt>()
            val so = v.obj(root, "sprites")
            for (id in so.keys()) {
                val s = v.obj(so, id)
                val wc = v.int(s, "w"); val hc = v.int(s, "h")
                if (wc !in 1..8 || hc !in 1..8) v.fail("sprite '$id' bad size")
                val outline = if (s.has("outline")) v.color(v.str(s, "outline")) else 0
                val fa = v.arr(s, "frames")
                if (fa.length() == 0 || fa.length() > 16) v.fail("sprite '$id' needs 1..16 frames")
                val frames = (0 until fa.length()).map { i ->
                    val px = IntArray(wc * CELL * hc * CELL)
                    rects(v, fa.opt(i) as? JSONArray ?: v.fail("frame is not an array"), px, wc * CELL, hc * CELL)
                    if (outline != 0) addOutline(px, wc * CELL, hc * CELL, outline)
                    px
                }
                sprites[id] = SpriteArt(id, wc, hc, frames)
            }
            return ArtConfig(tiles, sprites, parsePeople(v, v.obj(root, "people")))
        }

        private fun parsePeople(v: Jv, p: JSONObject): PeopleArt {
            val sa = v.arr(p, "skin"); val ha = v.arr(p, "hair")
            if (sa.length() == 0 || sa.length() > 8 || ha.length() == 0 || ha.length() > 8) v.fail("people needs 1..8 skin and hair colours")
            val skin = IntArray(sa.length()) { v.color(v.strAt(sa, it)) }
            val hair = IntArray(ha.length()) { v.color(v.strAt(ha, it)) }
            val cloth = v.obj(p, "cloth")
            val clothC = intArrayOf(v.color(v.str(cloth, "man")), v.color(v.str(cloth, "woman")))
            val dark = v.color(v.str(p, "dark"))
            val outline = v.color(v.str(p, "outline"))
            val fr = v.obj(p, "frames")
            val sexes = arrayOf(v.arr(fr, "man"), v.arr(fr, "woman"))
            for (s in sexes) if (s.length() != PERSON_FRAMES) v.fail("people frames need $PERSON_FRAMES entries")
            val out = ArrayList<IntArray>()
            for (sex in 0..1) for (si in skin.indices) for (hi in hair.indices) for (f in 0 until PERSON_FRAMES) {
                val px = IntArray(CELL * CELL)
                val tokens = mapOf("skin" to skin[si], "hair" to hair[hi], "cloth" to clothC[sex], "dark" to dark)
                rects(v, sexes[sex].opt(f) as? JSONArray ?: v.fail("frame is not an array"), px, CELL, CELL, tokens)
                addOutline(px, CELL, CELL, outline)
                out.add(px)
            }
            return PeopleArt(skin.size, hair.size, out)
        }

        /** Each rect is [colour, x, y, w, h]; later rects paint over earlier ones. */
        private fun rects(v: Jv, a: JSONArray, px: IntArray, w: Int, h: Int, tokens: Map<String, Int> = emptyMap()) {
            for (i in 0 until a.length()) {
                val r = a.opt(i) as? JSONArray ?: v.fail("rect is not an array")
                if (r.length() != 5) v.fail("rect needs 5 items")
                val cs = r.opt(0) as? String ?: v.fail("rect colour")
                val c = tokens[cs] ?: v.color(cs)
                val n = IntArray(4) { k -> (r.opt(k + 1) as? Int)?.takeIf { it >= 0 } ?: v.fail("bad rect number") }
                for (y in n[1] until minOf(h, n[1] + n[3])) for (x in n[0] until minOf(w, n[0] + n[2])) px[y * w + x] = c
            }
        }

        private fun addOutline(px: IntArray, w: Int, h: Int, color: Int) {
            val src = px.copyOf()
            for (y in 0 until h) for (x in 0 until w) {
                if (src[y * w + x] != 0) continue
                if ((x > 0 && src[y * w + x - 1] != 0) || (x < w - 1 && src[y * w + x + 1] != 0) ||
                    (y > 0 && src[(y - 1) * w + x] != 0) || (y < h - 1 && src[(y + 1) * w + x] != 0)) px[y * w + x] = color
            }
        }
    }
}
