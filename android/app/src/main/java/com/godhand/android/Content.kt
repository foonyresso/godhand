package com.godhand.android

import android.content.Context
import java.io.File
import java.security.MessageDigest

/**
 * Файли контент-пакета на пристрої: JSON гри й game.apk (код). Вбудована копія лежить в APK (assets).
 * Завантажені файли лежать у filesDir/content і перекривають вбудовані. Оновлюються окремо від APK.
 */
object Content {
    private lateinit var app: Context

    val dir: File get() = File(app.filesDir, "content")

    fun init(c: Context) {
        app = c.applicationContext
        // Новий APK містить свіжіший вбудований контент і код, тому старі завантажені файли скидаємо
        val marker = File(dir, "_shell")
        if (!marker.exists() || marker.readText() != BuildConfig.VERSION_CODE.toString()) {
            File(app.filesDir, "code").deleteRecursively()
            dir.deleteRecursively(); dir.mkdirs()
            marker.writeText(BuildConfig.VERSION_CODE.toString())
        }
    }

    fun downloaded(name: String): ByteArray? = File(dir, name).takeIf { it.exists() }?.readBytes()

    fun bundled(name: String): ByteArray? =
        try { app.assets.open(name).use { it.readBytes() } } catch (e: Exception) { null }

    fun bytes(name: String): ByteArray? = downloaded(name) ?: bundled(name)

    fun sha256(name: String): String? = bytes(name)?.let { hex(it) }

    fun sha256(f: File): String = hex(f.readBytes())

    private fun hex(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    var version: Int
        get() = File(dir, "_version").takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        set(v) { dir.mkdirs(); File(dir, "_version").writeText(v.toString()) }

    fun install(name: String, tmp: File) {
        val dst = File(dir, name)
        dst.delete()
        if (!tmp.renameTo(dst)) { tmp.copyTo(dst, true); tmp.delete() }
    }

    fun clearDownloaded() {
        dir.listFiles()?.filter { !it.name.startsWith("_") }?.forEach { it.delete() }
        version = 0
    }
}
