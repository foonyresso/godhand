package com.godhand.android.game.save

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/*
 * Save file layout (all numbers big-endian):
 *   header: magic "GHSV", format version u16, seed i64, world seconds f64, section count u16,
 *           per section: id u16, section version u8, raw length i32, stored length i32, crc32 of stored bytes i32,
 *           crc32 of everything above i32
 *   then the stored (deflated) bytes of every section, in table order.
 * Every later stage adds its own section id with its own version byte. A reader skips ids it does not know.
 * FORMAT_VERSION changes only when this container changes; a file with a higher one is refused, never half-loaded.
 */
const val SAVE_MAGIC = 0x47485356 // "GHSV"
const val FORMAT_VERSION = 1

const val SEC_META = 1      // sim counters, random streams, stock
const val SEC_MAP = 2       // tile layers
const val SEC_PEOPLE = 3
const val SEC_BUILDINGS = 4
const val SEC_VIEW = 5      // camera
const val SEC_NEEDS = 6     // Stage 3: food, tiredness, game over, bushes that grow back
const val SEC_FAMILY = 7    // Stage 4: Book of births, pregnancies

enum class SaveError { CORRUPT, TOO_NEW, INCOMPATIBLE }

class SaveException(val kind: SaveError, message: String) : Exception(message) {
    /** One line for the player (Ukrainian). */
    val userText: String get() = when (kind) {
        SaveError.CORRUPT -> "Збереження пошкоджене"
        SaveError.TOO_NEW -> "Збереження зроблене новішою грою. Оновіть гру"
        SaveError.INCOMPATIBLE -> "Збереження не підходить до цієї версії"
    }
}

fun corrupt(msg: String): Nothing = throw SaveException(SaveError.CORRUPT, msg)

/** A section before writing (raw bytes) or after reading (inflated bytes). */
class Section(val id: Int, val version: Int, val data: ByteArray, val fast: Boolean = false)

class ParsedSave(val formatVersion: Int, val seed: Long, val worldSeconds: Double, val sections: Map<Int, Section>) {
    fun need(id: Int): Section = sections[id] ?: corrupt("section $id is missing")
}

object SaveContainer {
    private const val MAX_SECTIONS = 64
    private const val MAX_RAW = 64 * 1024 * 1024

    fun write(seed: Long, worldSeconds: Double, sections: List<Section>): ByteArray {
        val stored = sections.map { s ->
            val b = ByteArrayOutputStream(maxOf(64, s.data.size / 4))
            val d = Deflater(if (s.fast) Deflater.BEST_SPEED else Deflater.DEFAULT_COMPRESSION)
            DeflaterOutputStream(b, d).use { it.write(s.data) }
            d.end()
            b.toByteArray()
        }
        val head = ByteArrayOutputStream()
        val out = DataOutputStream(head)
        out.writeInt(SAVE_MAGIC)
        out.writeShort(FORMAT_VERSION)
        out.writeLong(seed)
        out.writeDouble(worldSeconds)
        out.writeShort(sections.size)
        for ((i, s) in sections.withIndex()) {
            out.writeShort(s.id); out.writeByte(s.version)
            out.writeInt(s.data.size); out.writeInt(stored[i].size); out.writeInt(crc(stored[i]))
        }
        out.flush()
        val h = head.toByteArray()
        val all = ByteArrayOutputStream(h.size + 4 + stored.sumOf { it.size })
        all.write(h)
        DataOutputStream(all).writeInt(crc(h))
        for (b in stored) all.write(b)
        return all.toByteArray()
    }

    /** Parses and verifies the container. Throws [SaveException]: TOO_NEW for a newer format, CORRUPT for anything broken. */
    fun read(bytes: ByteArray): ParsedSave {
        try {
            val inp = DataInputStream(ByteArrayInputStream(bytes))
            if (bytes.size < 8 || inp.readInt() != SAVE_MAGIC) corrupt("not a GodHand save")
            val format = inp.readUnsignedShort()
            if (format > FORMAT_VERSION) throw SaveException(SaveError.TOO_NEW, "format $format, this game reads up to $FORMAT_VERSION")
            if (format < 1) corrupt("bad format $format")
            val seed = inp.readLong()
            val seconds = inp.readDouble()
            val count = inp.readUnsignedShort()
            if (count > MAX_SECTIONS) corrupt("too many sections")
            val ids = IntArray(count); val vers = IntArray(count); val raws = IntArray(count); val lens = IntArray(count); val crcs = IntArray(count)
            for (i in 0 until count) {
                ids[i] = inp.readUnsignedShort(); vers[i] = inp.readUnsignedByte()
                raws[i] = inp.readInt(); lens[i] = inp.readInt(); crcs[i] = inp.readInt()
                if (raws[i] < 0 || raws[i] > MAX_RAW || lens[i] < 0) corrupt("bad section size")
            }
            val headEnd = 4 + 2 + 8 + 8 + 2 + count * 15
            if (inp.readInt() != crc(bytes, 0, headEnd)) corrupt("header checksum")
            var pos = headEnd + 4
            val map = HashMap<Int, Section>()
            for (i in 0 until count) {
                if (lens[i] > bytes.size - pos) corrupt("file is cut short")
                if (crc(bytes, pos, lens[i]) != crcs[i]) corrupt("section ${ids[i]} checksum")
                val raw = ByteArray(raws[i])
                try {
                    DataInputStream(InflaterInputStream(ByteArrayInputStream(bytes, pos, lens[i]))).readFully(raw)
                } catch (e: java.io.IOException) { corrupt("section ${ids[i]} does not unpack") }
                pos += lens[i]
                map[ids[i]] = Section(ids[i], vers[i], raw)
            }
            if (pos != bytes.size) corrupt("extra bytes at the end")
            return ParsedSave(format, seed, seconds, map)
        } catch (e: SaveException) {
            throw e
        } catch (e: Exception) {
            corrupt("unreadable: ${e.javaClass.simpleName}")
        }
    }

    private fun crc(b: ByteArray, off: Int = 0, len: Int = b.size): Int { val c = CRC32(); c.update(b, off, len); return c.value.toInt() }
}
