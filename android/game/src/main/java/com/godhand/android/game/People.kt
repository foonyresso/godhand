package com.godhand.android.game

const val PERSON_CAP = 6000 // stress mode needs no resizing; only 2 slots are used in play
const val BLACK_SLOTS = 8   // unreachable nodes remembered per person
const val PATH_CAP = 160    // tiles per path buffer

// person states
const val S_IDLE = 0
const val S_WALK_TO_NODE = 1
const val S_WORK_NODE = 2
const val S_WALK_TO_STOCK = 3
const val S_DEPOSIT = 4
const val S_WALK_TO_SITE = 5
const val S_BUILD = 6
const val S_WANDER = 7
const val S_WALK_TO_EAT = 8   // walking to the stock (the wreck) to eat a ration
const val S_EAT = 9
const val S_WALK_TO_BED = 10  // walking to the hut (or the campfire) to sleep
const val S_SLEEP = 11
const val S_DEAD = 12

// what the activity line says (UI maps codes to Ukrainian text)
const val A_IDLE = 0
const val A_WANDER = 1
const val A_TO_TREE = 2
const val A_CHOP = 3
const val A_TO_BOULDER = 4
const val A_BREAK = 5
const val A_CARRY = 6
const val A_TO_SITE = 7
const val A_BUILD = 8
const val A_NO_NODES = 9
const val A_NO_PATH = 10
const val A_TO_EAT = 11
const val A_EAT = 12
const val A_TO_BED = 13
const val A_SLEEP = 14
const val A_NO_FOOD = 15
const val A_DEAD = 16
const val A_TO_BUSH = 17
const val A_PICK = 18

const val KIND_NONE = 0
const val KIND_WOOD = 1
const val KIND_STONE = 2
const val KIND_FOOD = 3
const val KIND_COUNT = 4 // KIND_NONE + resources; the stock window lists 1 until KIND_COUNT

/** Basic person model for the card (GAME_DESIGN 4.2-4.4a): traits are a bit mask, skills are levels with experience (see Skills.kt). */
const val TRAIT_COUNT = 6
const val NEVER_DAY = -1_000_000

/** People as parallel arrays (SoA). Positions are floats in world units; prevX/prevY are for render interpolation. */
class People {
    var count = 0
    val x = FloatArray(PERSON_CAP)
    val y = FloatArray(PERSON_CAP)
    val prevX = FloatArray(PERSON_CAP)
    val prevY = FloatArray(PERSON_CAP)
    val state = ByteArray(PERSON_CAP)
    val activity = ByteArray(PERSON_CAP)
    val jobTile = IntArray(PERSON_CAP) { -1 }   // node tile index, or building index for builders
    val timer = FloatArray(PERSON_CAP)           // work / pause timer
    val carryKind = ByteArray(PERSON_CAP)
    val carryAmt = ByteArray(PERSON_CAP)
    val sex = ByteArray(PERSON_CAP)              // 0 man, 1 woman
    val nameIdx = ShortArray(PERSON_CAP)
    val skin = ByteArray(PERSON_CAP)
    val hair = ByteArray(PERSON_CAP)
    val facing = ByteArray(PERSON_CAP)           // 0 right, 1 left
    val age = ByteArray(PERSON_CAP)              // years
    val traits = IntArray(PERSON_CAP)            // bit mask over TRAIT_COUNT
    val skills = ShortArray(PERSON_CAP * SKILL_CAP)  // level 1..maxLevel per skill (people.json), see SK_*
    val skillXp = IntArray(PERSON_CAP * SKILL_CAP)   // total xp per skill; the level follows from it (SkillCurve)
    /** Needs (Stage 3): food in days (full = 1..foodMax), tiredness 0..1, seconds spent at zero food. */
    val food = FloatArray(PERSON_CAP) { 1f }
    val tired = FloatArray(PERSON_CAP)
    val starving = FloatArray(PERSON_CAP)
    /** Book of births (Stage 4). A person id is the slot index and never changes: nobody is removed, the dead stay as dead. */
    val birthDay = IntArray(PERSON_CAP)                  // game day of birth (founders: counted back from their age; may be below 1)
    val fatherId = IntArray(PERSON_CAP) { -1 }           // -1 = unknown (the founders)
    val motherId = IntArray(PERSON_CAP) { -1 }
    val deathDay = IntArray(PERSON_CAP)                  // 0 = alive
    val dueAt = DoubleArray(PERSON_CAP)                  // world second of the birth if pregnant, else 0
    val dueFather = IntArray(PERSON_CAP) { -1 }
    val lastBirthDay = IntArray(PERSON_CAP) { NEVER_DAY }
    val freeJob = BooleanArray(PERSON_CAP)       // gathering with no task waiting: any task takes priority
    val dummy = BooleanArray(PERSON_CAP)         // stress walkers: local steering, no pathfinding

    // path following: a pooled buffer, PATH_CAP tiles per person
    val path = IntArray(PERSON_CAP * PATH_CAP)
    val pathLen = ShortArray(PERSON_CAP)
    val pathPos = ShortArray(PERSON_CAP)
    // current goal (for replanning): rectangle and mode
    val goalX = IntArray(PERSON_CAP)
    val goalY = IntArray(PERSON_CAP)
    val goalW = IntArray(PERSON_CAP)
    val goalH = IntArray(PERSON_CAP)
    val goalAdj = BooleanArray(PERSON_CAP)
    // a node this person failed to reach is skipped for a while
    val blackTile = IntArray(PERSON_CAP * BLACK_SLOTS) { -1 }  // ring of BLACK_SLOTS tiles per person
    val blackUntil = FloatArray(PERSON_CAP * BLACK_SLOTS)
    val blackHead = ByteArray(PERSON_CAP)
    val reservedSince = FloatArray(PERSON_CAP)
    val tripStart = FloatArray(PERSON_CAP)
    val siteJob = IntArray(PERSON_CAP) { -1 } // building index being built, or -1
    // dummy walkers
    val vx = FloatArray(PERSON_CAP)
    val vy = FloatArray(PERSON_CAP)

    fun skill(p: Int, k: Int) = skills[p * SKILL_CAP + k].toInt()
    fun skillXp(p: Int, k: Int) = skillXp[p * SKILL_CAP + k]
    fun hasTrait(p: Int, t: Int) = (traits[p] shr t) and 1 == 1

    fun tileX(i: Int) = (x[i] / TILE).toInt()
    fun tileY(i: Int) = (y[i] / TILE).toInt()
}
