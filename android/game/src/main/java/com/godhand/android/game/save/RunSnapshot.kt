package com.godhand.android.game.save

import com.godhand.android.content.BuildingsConfig
import com.godhand.android.content.PeopleConfig
import com.godhand.android.content.WorldConfig
import com.godhand.android.game.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer

/** Where the camera looked (saved so that Continue shows the same place). */
class ViewState(val camX: Float, val camY: Float, val zoom: Float)

/** A finished run read back from a file. Nothing is committed until all of it has been read and checked. */
class RestoredRun(val sim: GameSim, val view: ViewState?)

/**
 * A run frozen at the end of a sim step. [take] copies the data on the caller's thread (fast, no compression);
 * [encode] compresses and builds the file bytes and can run on a worker thread.
 */
class RunSnapshot private constructor(val seed: Long, val worldSeconds: Double, private val sections: List<Section>, val seq: Long) {
    fun encode(): ByteArray = SaveContainer.write(seed, worldSeconds, sections)

    companion object {
        private var counter = 0L

        fun take(sim: GameSim, view: ViewState?): RunSnapshot {
            val list = ArrayList<Section>()
            list.add(Section(SEC_META, V_META, writeMeta(sim)))
            list.add(Section(SEC_MAP, V_MAP, writeMap(sim.map), fast = true))
            list.add(Section(SEC_PEOPLE, V_PEOPLE, writePeople(sim)))
            list.add(Section(SEC_BUILDINGS, V_BUILDINGS, writeBuildings(sim)))
            list.add(Section(SEC_NEEDS, V_NEEDS, writeNeeds(sim)))
            list.add(Section(SEC_FAMILY, V_FAMILY, writeFamily(sim)))
            if (view != null) list.add(Section(SEC_VIEW, V_VIEW, bytes { it.writeFloat(view.camX); it.writeFloat(view.camY); it.writeFloat(view.zoom) }))
            return RunSnapshot(sim.map.seed, sim.worldSeconds, list, ++counter)
        }

        // section versions this build reads and writes
        const val V_META = 1
        const val V_MAP = 1
        const val V_PEOPLE = 1
        const val V_BUILDINGS = 1
        const val V_VIEW = 1
        const val V_NEEDS = 1
        const val V_FAMILY = 1

        internal fun bytes(f: (DataOutputStream) -> Unit): ByteArray {
            val b = ByteArrayOutputStream()
            DataOutputStream(b).use(f)
            return b.toByteArray()
        }

        private fun writeMeta(sim: GameSim) = bytes { o ->
            o.writeFloat(sim.time); o.writeFloat(sim.plannerAcc)
            o.writeLong(sim.rng.state); o.writeLong(sim.charRng.state)
            o.writeBoolean(sim.stage1Done); o.writeInt(sim.tripCount); o.writeFloat(sim.tripSeconds)
            for (a in arrayOf(sim.stock, sim.gathered, sim.spent)) { o.writeByte(a.size); for (v in a) o.writeInt(v) }
        }

        /** Stage 3: food and tiredness of people, the game-over flag, bushes that grow back. A save without it comes from before Stage 3. */
        private fun writeNeeds(sim: GameSim) = bytes { o ->
            val pp = sim.people
            o.writeBoolean(sim.needsOn); o.writeBoolean(sim.gameOver); o.writeInt(sim.overDay)
            o.writeInt(sim.eaten); o.writeBoolean(sim.survivedGoal); o.writeLong(sim.needRng.state)
            o.writeInt(sim.realCount)
            for (p in 0 until sim.realCount) { o.writeFloat(pp.food[p]); o.writeFloat(pp.tired[p]); o.writeFloat(pp.starving[p]) }
            o.writeInt(sim.regrowCount)
            for (k in 0 until sim.regrowCount) { o.writeInt(sim.regrowTile[k]); o.writeUTF(sim.world.objects[sim.regrowType[k] - 1].id); o.writeDouble(sim.regrowAt[k]) }
        }

        /** Stage 4: the Book of births (parents, birth and death days) and pregnancies. A save without it comes from before Stage 4. */
        private fun writeFamily(sim: GameSim) = bytes { o ->
            val pp = sim.people
            o.writeBoolean(sim.familyOn); o.writeLong(sim.famRng.state); o.writeInt(sim.lastFamilyDay)
            o.writeInt(sim.realCount)
            for (p in 0 until sim.realCount) {
                o.writeInt(pp.birthDay[p]); o.writeInt(pp.fatherId[p]); o.writeInt(pp.motherId[p]); o.writeInt(pp.deathDay[p])
                o.writeDouble(pp.dueAt[p]); o.writeInt(pp.dueFather[p]); o.writeInt(pp.lastBirthDay[p])
            }
        }

        private fun readFamily(data: ByteArray, sim: GameSim) {
            val i = DataInputStream(ByteArrayInputStream(data))
            val pp = sim.people
            sim.familyOn = i.readBoolean(); sim.famRng.state = i.readLong(); sim.lastFamilyDay = i.readInt()
            val n = i.readInt()
            if (n != sim.realCount) corrupt("family of $n people, run has ${sim.realCount}")
            for (p in 0 until n) {
                pp.birthDay[p] = i.readInt(); pp.fatherId[p] = i.readInt(); pp.motherId[p] = i.readInt(); pp.deathDay[p] = i.readInt()
                pp.dueAt[p] = i.readDouble(); pp.dueFather[p] = i.readInt(); pp.lastBirthDay[p] = i.readInt()
                if (pp.fatherId[p] < -1 || pp.fatherId[p] >= n || pp.motherId[p] < -1 || pp.motherId[p] >= n || pp.dueFather[p] < -1 || pp.dueFather[p] >= n) corrupt("person $p has bad parents")
                if (!pp.dueAt[p].isFinite()) corrupt("person $p has a bad due time")
            }
        }

        private fun readNeeds(data: ByteArray, sim: GameSim) {
            val i = DataInputStream(ByteArrayInputStream(data))
            val pp = sim.people
            sim.needsOn = i.readBoolean(); sim.gameOver = i.readBoolean(); sim.overDay = i.readInt()
            sim.eaten = i.readInt(); sim.survivedGoal = i.readBoolean(); sim.needRng.state = i.readLong()
            val n = i.readInt()
            if (n != sim.realCount) corrupt("needs of $n people, run has ${sim.realCount}")
            for (p in 0 until n) {
                pp.food[p] = i.readFloat(); pp.tired[p] = i.readFloat(); pp.starving[p] = i.readFloat()
                if (!pp.food[p].isFinite() || !pp.tired[p].isFinite() || !pp.starving[p].isFinite()) corrupt("person $p has bad needs")
            }
            val r = i.readInt()
            if (r < 0 || r > GameSim.REGROW_CAP) corrupt("bad regrow count")
            var kept = 0
            for (k in 0 until r) {
                val t = i.readInt(); val id = i.readUTF(); val at = i.readDouble()
                val type = sim.world.objectIndex(id)
                if (t < 0 || t >= sim.map.size) corrupt("bad regrow tile")
                if (type <= 0) continue // this bush kind is gone from the content: it just stays bare
                sim.regrowTile[kept] = t; sim.regrowType[kept] = type.toByte(); sim.regrowAt[kept] = at; kept++
            }
            sim.regrowCount = kept
        }

        private fun writeMap(map: GameMap): ByteArray {
            val n = map.size
            val head = bytes { o ->
                o.writeInt(map.width); o.writeInt(map.height); o.writeInt(map.landingX); o.writeInt(map.landingY)
                o.writeByte(map.cfg.ground.size); for (g in map.cfg.ground) o.writeUTF(g.id)
                o.writeByte(map.cfg.objects.size); for (g in map.cfg.objects) o.writeUTF(g.id)
            }
            val raw = ByteBuffer.allocate(head.size + n * 3 + n * 4)
            raw.put(head); raw.put(map.ground); raw.put(map.obj); raw.put(map.objAmt)
            raw.asShortBuffer().put(map.bld).put(map.reservedBy)
            return raw.array()
        }

        private fun writePeople(sim: GameSim) = bytes { o ->
            val pp = sim.people
            o.writeInt(sim.realCount); o.writeByte(SKILL_CAP)
            for (p in 0 until sim.realCount) {
                o.writeFloat(pp.x[p]); o.writeFloat(pp.y[p]); o.writeFloat(pp.prevX[p]); o.writeFloat(pp.prevY[p])
                o.writeByte(pp.state[p].toInt()); o.writeByte(pp.activity[p].toInt()); o.writeInt(pp.jobTile[p]); o.writeFloat(pp.timer[p])
                o.writeByte(pp.carryKind[p].toInt()); o.writeByte(pp.carryAmt[p].toInt())
                o.writeByte(pp.sex[p].toInt()); o.writeShort(pp.nameIdx[p].toInt()); o.writeByte(pp.skin[p].toInt()); o.writeByte(pp.hair[p].toInt())
                o.writeByte(pp.facing[p].toInt()); o.writeByte(pp.age[p].toInt()); o.writeInt(pp.traits[p])
                for (k in 0 until SKILL_CAP) o.writeInt(pp.skillXp[p * SKILL_CAP + k])
                o.writeBoolean(pp.freeJob[p])
                val len = pp.pathLen[p].toInt()
                o.writeShort(len); o.writeShort(pp.pathPos[p].toInt())
                for (j in 0 until len) o.writeInt(pp.path[p * PATH_CAP + j])
                o.writeInt(pp.goalX[p]); o.writeInt(pp.goalY[p]); o.writeInt(pp.goalW[p]); o.writeInt(pp.goalH[p]); o.writeBoolean(pp.goalAdj[p])
                for (j in 0 until BLACK_SLOTS) { o.writeInt(pp.blackTile[p * BLACK_SLOTS + j]); o.writeFloat(pp.blackUntil[p * BLACK_SLOTS + j]) }
                o.writeByte(pp.blackHead[p].toInt())
                o.writeFloat(pp.reservedSince[p]); o.writeFloat(pp.tripStart[p]); o.writeInt(pp.siteJob[p])
            }
        }

        private fun writeBuildings(sim: GameSim) = bytes { o ->
            val b = sim.buildings
            o.writeInt(b.count)
            for (i in 0 until b.count) {
                o.writeUTF(sim.bcfg.types[b.type[i]].id)
                o.writeBoolean(b.alive[i]); o.writeInt(b.tx[i]); o.writeInt(b.ty[i]); o.writeInt(b.w[i]); o.writeInt(b.h[i])
                o.writeByte(b.state[i].toInt()); o.writeFloat(b.progress[i]); o.writeFloat(b.work[i]); o.writeInt(b.builder[i])
            }
        }

        // ======================= reading =======================

        /**
         * Rebuilds the run from file bytes. Throws [SaveException] (CORRUPT, TOO_NEW, INCOMPATIBLE) and leaves nothing half-made:
         * the result is a brand-new sim, the caller swaps it in only when this returns.
         */
        fun restore(bytes: ByteArray, world: WorldConfig, pcfg: PeopleConfig, bcfg: BuildingsConfig): RestoredRun {
            val parsed = SaveContainer.read(bytes)
            try {
                for ((id, s) in parsed.sections) {
                    val known = when (id) { SEC_META -> V_META; SEC_MAP -> V_MAP; SEC_PEOPLE -> V_PEOPLE; SEC_BUILDINGS -> V_BUILDINGS; SEC_VIEW -> V_VIEW; SEC_NEEDS -> V_NEEDS; SEC_FAMILY -> V_FAMILY; else -> continue }
                    if (s.version > known) throw SaveException(SaveError.TOO_NEW, "section $id version ${s.version}, this game reads up to $known")
                    if (s.version < 1) corrupt("section $id version 0")
                }
                val map = readMap(parsed.need(SEC_MAP).data, parsed.seed, world)
                val sim = GameSim(map, map.cfg, pcfg, bcfg)
                sim.worldSeconds = parsed.worldSeconds
                readBuildings(parsed.need(SEC_BUILDINGS).data, sim)
                readPeople(parsed.need(SEC_PEOPLE).data, sim)
                readMeta(parsed.need(SEC_META).data, sim)
                val needs = parsed.sections[SEC_NEEDS]
                if (needs != null) readNeeds(needs.data, sim) else sim.needsOn = false // a run from before Stage 3 has no berries: nobody starves in it
                val family = parsed.sections[SEC_FAMILY]
                if (family != null) readFamily(family.data, sim) else for (p in 0 until sim.realCount) sim.setBirthFromAge(p) // a run from before Stage 4: the founders get birth days from their age
                checkLinks(sim)
                val view = parsed.sections[SEC_VIEW]?.let { s ->
                    val i = DataInputStream(ByteArrayInputStream(s.data))
                    ViewState(i.readFloat(), i.readFloat(), i.readFloat())
                }
                return RestoredRun(sim, view)
            } catch (e: SaveException) {
                throw e
            } catch (e: Exception) {
                corrupt("bad contents: ${e.javaClass.simpleName} ${e.message}")
            }
        }

        private fun readMeta(data: ByteArray, sim: GameSim) {
            val i = DataInputStream(ByteArrayInputStream(data))
            sim.time = i.readFloat(); sim.plannerAcc = i.readFloat()
            sim.rng.state = i.readLong(); sim.charRng.state = i.readLong()
            sim.stage1Done = i.readBoolean(); sim.tripCount = i.readInt(); sim.tripSeconds = i.readFloat()
            for (a in arrayOf(sim.stock, sim.gathered, sim.spent)) {
                val n = i.readUnsignedByte()
                for (k in 0 until n) { val v = i.readInt(); if (k < a.size) a[k] = v }
            }
        }

        private fun readMap(data: ByteArray, seed: Long, world: WorldConfig): GameMap {
            val src = ByteArrayInputStream(data)
            val i = DataInputStream(src)
            val w = i.readInt(); val h = i.readInt(); val lx = i.readInt(); val ly = i.readInt()
            if (w < 32 || h < 32 || w % 32 != 0 || h % 32 != 0 || w > 4096 || h > 4096) corrupt("bad map size $w x $h")
            val gIds = List(i.readUnsignedByte()) { i.readUTF() }
            val oIds = List(i.readUnsignedByte()) { i.readUTF() }
            val gMap = IntArray(gIds.size) { k -> world.groundIndex(gIds[k]).also { if (it < 0) throw SaveException(SaveError.INCOMPATIBLE, "ground '${gIds[k]}' is gone") } }
            val oMap = IntArray(oIds.size + 1) { k -> if (k == 0) 0 else world.objectIndex(oIds[k - 1]).also { if (it <= 0) throw SaveException(SaveError.INCOMPATIBLE, "object '${oIds[k - 1]}' is gone") } }
            val map = GameMap(world.withMapSize(w, h), seed)
            val n = map.size
            val headLen = data.size - src.available()
            if (data.size != headLen + n * 7) corrupt("map layers have the wrong size")
            val buf = ByteBuffer.wrap(data, headLen, n * 7)
            val bg = ByteArray(n); buf.get(bg)
            for (t in 0 until n) { val g = bg[t].toInt(); if (g < 0 || g >= gMap.size) corrupt("bad ground at $t"); map.ground[t] = gMap[g].toByte() }
            val bo = ByteArray(n); buf.get(bo)
            for (t in 0 until n) { val o = bo[t].toInt(); if (o < 0 || o >= oMap.size) corrupt("bad object at $t"); map.obj[t] = oMap[o].toByte() }
            buf.get(map.objAmt)
            buf.asShortBuffer().also { it.get(map.bld); it.get(map.reservedBy) }
            map.landingX = lx; map.landingY = ly
            for (t in 0 until n) {
                val o = map.obj[t].toInt()
                if (o != 0) { val c = (t / w / CHUNK) * map.chunksX + (t % w) / CHUNK; map.chunkNodes[o][c]++ }
            }
            map.recomputeAllNav()
            return map
        }

        private fun readBuildings(data: ByteArray, sim: GameSim) {
            val i = DataInputStream(ByteArrayInputStream(data))
            val b = sim.buildings
            val n = i.readInt()
            if (n < 0 || n > BUILDING_CAP) corrupt("bad building count")
            for (k in 0 until n) {
                val id = i.readUTF()
                val t = sim.bcfg.index(id)
                if (t < 0) throw SaveException(SaveError.INCOMPATIBLE, "building '$id' is gone")
                b.type[k] = t
                b.alive[k] = i.readBoolean(); b.tx[k] = i.readInt(); b.ty[k] = i.readInt(); b.w[k] = i.readInt(); b.h[k] = i.readInt()
                b.state[k] = i.readByte(); b.progress[k] = i.readFloat(); b.work[k] = i.readFloat(); b.builder[k] = i.readInt()
            }
            b.count = n
        }

        private fun readPeople(data: ByteArray, sim: GameSim) {
            val i = DataInputStream(ByteArrayInputStream(data))
            val pp = sim.people
            val n = i.readInt(); val cap = i.readUnsignedByte()
            if (n < 0 || n > PERSON_CAP) corrupt("bad people count")
            val levels = sim.pcfg.skills.list.size
            for (p in 0 until n) {
                pp.x[p] = i.readFloat(); pp.y[p] = i.readFloat(); pp.prevX[p] = i.readFloat(); pp.prevY[p] = i.readFloat()
                pp.state[p] = i.readByte(); pp.activity[p] = i.readByte(); pp.jobTile[p] = i.readInt(); pp.timer[p] = i.readFloat()
                pp.carryKind[p] = i.readByte(); pp.carryAmt[p] = i.readByte()
                pp.sex[p] = i.readByte(); pp.nameIdx[p] = i.readShort(); pp.skin[p] = i.readByte(); pp.hair[p] = i.readByte()
                pp.facing[p] = i.readByte(); pp.age[p] = i.readByte(); pp.traits[p] = i.readInt()
                // experience is the truth; levels are recomputed from it with the current curve (people.json)
                for (k in 0 until cap) {
                    val xp = i.readInt()
                    if (k < SKILL_CAP) pp.skillXp[p * SKILL_CAP + k] = if (k < levels) xp.coerceIn(0, sim.curve.total) else xp
                }
                for (k in 0 until levels) pp.skills[p * SKILL_CAP + k] = sim.curve.levelOf(pp.skillXp[p * SKILL_CAP + k]).toShort()
                pp.freeJob[p] = i.readBoolean()
                val len = i.readUnsignedShort(); val pos = i.readUnsignedShort()
                if (len > PATH_CAP || pos > len) corrupt("bad path")
                pp.pathLen[p] = len.toShort(); pp.pathPos[p] = pos.toShort()
                for (j in 0 until len) pp.path[p * PATH_CAP + j] = i.readInt()
                pp.goalX[p] = i.readInt(); pp.goalY[p] = i.readInt(); pp.goalW[p] = i.readInt(); pp.goalH[p] = i.readInt(); pp.goalAdj[p] = i.readBoolean()
                for (j in 0 until BLACK_SLOTS) { pp.blackTile[p * BLACK_SLOTS + j] = i.readInt(); pp.blackUntil[p * BLACK_SLOTS + j] = i.readFloat() }
                pp.blackHead[p] = i.readByte()
                pp.reservedSince[p] = i.readFloat(); pp.tripStart[p] = i.readFloat(); pp.siteJob[p] = i.readInt()
            }
            pp.count = n
            sim.realCount = n
        }

        /** Cross-checks that every index in the loaded state points inside its array, so the sim never crashes on a damaged file. */
        private fun checkLinks(sim: GameSim) {
            val map = sim.map; val pp = sim.people; val b = sim.buildings
            for (p in 0 until pp.count) {
                val tx = pp.tileX(p); val ty = pp.tileY(p)
                if (!pp.x[p].isFinite() || !pp.y[p].isFinite() || !map.inside(tx, ty)) corrupt("person $p is outside the map")
                if (pp.state[p] < 0 || pp.state[p] > S_DEAD) corrupt("person $p has a bad state")
                if (pp.jobTile[p] < -1 || pp.jobTile[p] >= map.size) corrupt("person $p has a bad job")
                if (pp.siteJob[p] < -1 || pp.siteJob[p] >= b.count) corrupt("person $p has a bad site")
                if (pp.blackHead[p] < 0 || pp.blackHead[p] >= BLACK_SLOTS) corrupt("person $p has a bad ring")
                for (j in 0 until pp.pathLen[p]) { val t = pp.path[p * PATH_CAP + j]; if (t < 0 || t >= map.size) corrupt("person $p has a bad path") }
                if (pp.carryKind[p] < 0 || pp.carryKind[p] >= KIND_COUNT) corrupt("person $p carries a bad kind")
            }
            for (k in 0 until b.count) {
                if (b.type[k] < 0) corrupt("bad building type")
                if (b.builder[k] < -1 || b.builder[k] >= pp.count) corrupt("building $k has a bad builder")
                if (b.alive[k] && (b.w[k] < 1 || b.h[k] < 1 || b.tx[k] < 0 || b.ty[k] < 0 || b.tx[k] + b.w[k] > map.width || b.ty[k] + b.h[k] > map.height)) corrupt("building $k is outside the map")
            }
            for (t in 0 until map.size) {
                if (map.bld[t] < 0 || map.bld[t] > b.count) corrupt("tile $t has a bad building")
                if (map.reservedBy[t] < 0 || map.reservedBy[t] > pp.count) corrupt("tile $t has a bad reservation")
            }
        }
    }
}
