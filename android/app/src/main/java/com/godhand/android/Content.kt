package com.godhand.android

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Контент-пакет: units.json (статистика, баланс) і sprites.json (вигляд персонажів).
 * Вбудована копія лежить в APK (assets). Завантажені файли лежать у filesDir/content
 * і перекривають вбудовані. Оновлюються окремо від APK.
 */
object Content {
    private lateinit var app: Context

    val dir: File get() = File(app.filesDir, "content")

    fun init(c: Context) {
        app = c.applicationContext
        // Новий APK містить свіжіший вбудований контент, тому старі завантажені файли скидаємо
        val marker = File(dir, "_shell")
        if (!marker.exists() || marker.readText() != BuildConfig.VERSION_CODE.toString()) {
            dir.deleteRecursively(); dir.mkdirs()
            marker.writeText(BuildConfig.VERSION_CODE.toString())
        }
    }

    private fun bytes(name: String): ByteArray? {
        val f = File(dir, name)
        return if (f.exists()) f.readBytes()
        else try { app.assets.open(name).use { it.readBytes() } } catch (e: Exception) { null }
    }

    fun sha256(name: String): String? {
        val b = bytes(name) ?: return null
        return MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    }

    fun sha256(f: File): String =
        MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }

    var version: Int
        get() = File(dir, "_version").takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        set(v) { File(dir, "_version").writeText(v.toString()) }

    fun install(name: String, tmp: File) {
        val dst = File(dir, name)
        dst.delete()
        if (!tmp.renameTo(dst)) { tmp.copyTo(dst, true); tmp.delete() }
    }

    /** Прочитати пакет у Stats і Sprites. Якщо завантажений пакет битий, повертаємось до вбудованого. */
    fun load() {
        try {
            apply()
        } catch (e: Exception) {
            dir.listFiles()?.filter { !it.name.startsWith("_") }?.forEach { it.delete() }
            version = 0
            // битий вбудований пакет не повинен валити запуск: залишаються значення за замовчуванням
            try { apply() } catch (e2: Exception) { }
        }
    }

    /** Конфіг нової гри (world.json тощо). Битий завантажений файл замінюється вбудованим. */
    @Volatile var config: com.godhand.android.content.LoadedConfig? = null

    private fun loadConfig() {
        config = com.godhand.android.content.ConfigLoader.load(
            { name -> File(dir, name).takeIf { it.exists() }?.readText() },
            { name -> app.assets.open(name).use { String(it.readBytes()) } },
        )
    }

    private fun apply() {
        loadConfig()
        Stats.load(JSONObject(String(bytes("units.json")!!)))
        Sprites.build(JSONObject(String(bytes("sprites.json")!!)))
    }
}
