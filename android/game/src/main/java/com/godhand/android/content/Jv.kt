package com.godhand.android.content

import org.json.JSONArray
import org.json.JSONObject

/** Content file is invalid. The whole file is rejected, nothing is half-applied. */
class ConfigException(file: String, msg: String) : Exception("$file: $msg")

/** Strict JSON readers: missing key, wrong type or negative number rejects the file. */
class Jv(private val file: String) {
    fun fail(msg: String): Nothing = throw ConfigException(file, msg)

    fun obj(o: JSONObject, key: String): JSONObject =
        o.opt(key) as? JSONObject ?: fail("missing object '$key'")

    fun arr(o: JSONObject, key: String): JSONArray =
        o.opt(key) as? JSONArray ?: fail("missing array '$key'")

    fun str(o: JSONObject, key: String): String =
        o.opt(key) as? String ?: fail("missing string '$key'")

    fun bool(o: JSONObject, key: String): Boolean =
        o.opt(key) as? Boolean ?: fail("missing boolean '$key'")

    fun num(o: JSONObject, key: String): Double {
        val v = o.opt(key) as? Number ?: fail("missing number '$key'")
        val d = v.toDouble()
        if (d.isNaN() || d.isInfinite() || d < 0.0) fail("bad number '$key'")
        return d
    }

    fun int(o: JSONObject, key: String): Int {
        val d = num(o, key)
        if (d != Math.floor(d) || d > 1e9) fail("'$key' must be an integer")
        return d.toInt()
    }

    fun objAt(a: JSONArray, i: Int): JSONObject = a.opt(i) as? JSONObject ?: fail("item $i is not an object")
    fun strAt(a: JSONArray, i: Int): String = a.opt(i) as? String ?: fail("item $i is not a string")

    fun color(s: String): Int {
        if (!Regex("#[0-9a-fA-F]{6}").matches(s)) fail("bad color '$s'")
        return 0xFF000000.toInt() or s.substring(1).toInt(16)
    }
}
