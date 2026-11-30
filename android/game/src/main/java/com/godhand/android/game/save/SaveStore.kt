package com.godhand.android.game.save

import java.io.File
import java.io.FileOutputStream

/**
 * The one save slot on disk. A write goes to a temporary file, is flushed, then renamed over the old save,
 * so a crash in the middle leaves the previous save whole. Writes may come from a worker thread: [lock] keeps
 * them in order and an older snapshot never replaces a newer one.
 */
class SaveStore(private val dir: File) {
    private val file = File(dir, "run.ghs")
    private val tmp = File(dir, "run.ghs.tmp")
    private val mark = File(dir, "resume.mark")
    private val lock = Any()
    private var written = 0L

    fun exists(): Boolean = file.isFile && file.length() > 0

    fun read(): ByteArray? = synchronized(lock) { if (exists()) file.readBytes() else null }

    /** Writes [bytes] for the snapshot numbered [seq]; false if a newer snapshot was already written (nothing done). */
    fun write(seq: Long, bytes: ByteArray): Boolean = synchronized(lock) {
        if (seq < written) return false
        dir.mkdirs()
        FileOutputStream(tmp).use { it.write(bytes); it.flush(); it.fd.sync() }
        if (!tmp.renameTo(file)) { file.delete(); if (!tmp.renameTo(file)) throw java.io.IOException("cannot replace the save") }
        written = seq
        true
    }

    fun delete() = synchronized(lock) { file.delete(); tmp.delete(); mark.delete(); Unit }

    /** A run was saved because an update is about to be installed: the next start should carry on with it. */
    fun markResume(shellVersion: Int, packageVersion: Int) = synchronized(lock) {
        try { dir.mkdirs(); mark.writeText("$shellVersion $packageVersion") } catch (e: Exception) { }
    }

    /** True once if the marker was written by an older version of the game than this one (an update really happened). */
    fun takeResume(shellVersion: Int, packageVersion: Int): Boolean = synchronized(lock) {
        if (!mark.isFile) return false
        val text = try { mark.readText() } catch (e: Exception) { "" }
        mark.delete()
        text.isNotEmpty() && text != "$shellVersion $packageVersion" && exists()
    }
}
