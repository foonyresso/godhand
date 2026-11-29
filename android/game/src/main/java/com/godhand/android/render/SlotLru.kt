package com.godhand.android.render

/**
 * Least-recently-used mapping from a key to one of [capacity] slots. A slot is reused after eviction,
 * so the number of bitmaps behind it never grows above [capacity]. Pure logic, no Android.
 */
class SlotLru(val capacity: Int) {
    private val keyOfSlot = IntArray(capacity) { -1 }
    private val stamp = LongArray(capacity)
    private var clock = 0L
    private val slotOfKey = HashMap<Int, Int>()

    var used = 0; private set

    /** Slot holding [key], or -1. Marks it as recently used. */
    fun find(key: Int): Int {
        val s = slotOfKey[key] ?: return -1
        stamp[s] = ++clock
        return s
    }

    /** Take a slot for [key] (evicting the oldest if full). Caller must fill it. */
    fun take(key: Int, protect: (Int) -> Boolean = { false }): Int {
        var best = -1
        for (s in 0 until capacity) {
            if (keyOfSlot[s] == -1) { best = s; break }
            if (protect(keyOfSlot[s])) continue
            if (best == -1 || stamp[s] < stamp[best]) best = s
        }
        if (best == -1) return -1
        if (keyOfSlot[best] != -1) slotOfKey.remove(keyOfSlot[best]) else used++
        keyOfSlot[best] = key
        slotOfKey[key] = best
        stamp[best] = ++clock
        return best
    }

    fun clear() { slotOfKey.clear(); keyOfSlot.fill(-1); used = 0 }
}
