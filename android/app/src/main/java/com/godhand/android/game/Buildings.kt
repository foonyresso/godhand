package com.godhand.android.game

const val BUILDING_CAP = 64
const val B_SITE = 0
const val B_DONE = 1

/** Buildings and construction sites. Type = index into BuildingsConfig.types. Index 0 of the list is the wreck. */
class Buildings {
    var count = 0
    val alive = BooleanArray(BUILDING_CAP)
    val type = IntArray(BUILDING_CAP)
    val tx = IntArray(BUILDING_CAP)
    val ty = IntArray(BUILDING_CAP)
    val w = IntArray(BUILDING_CAP)
    val h = IntArray(BUILDING_CAP)
    val state = ByteArray(BUILDING_CAP)
    val progress = FloatArray(BUILDING_CAP) // seconds of work done
    val work = FloatArray(BUILDING_CAP)     // seconds of work needed
    val builder = IntArray(BUILDING_CAP) { -1 }

    fun find(typeIdx: Int, doneOnly: Boolean = false): Int {
        for (i in 0 until count) if (alive[i] && type[i] == typeIdx && (!doneOnly || state[i].toInt() == B_DONE)) return i
        return -1
    }
}
