package com.godhand.android

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.godhand.android.api.API_LEVEL
import com.godhand.android.api.GameEntry
import dalvik.system.DexClassLoader
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Завантажує код гри (game.apk) окремо від оболонки.
 * Береться завантажений game.apk, якщо він пройшов перевірки (хеш, підпис тим самим ключем, API_LEVEL).
 * Інакше вбудований в APK. Код грузиться з приватної папки гри й помічений лише для читання (вимога Android 14).
 */
object CodeLoader {
    const val FILE = "game.apk"
    const val ENTRY = "com.godhand.android.GameEntryImpl"

    class Loaded(val entry: GameEntry, val source: String)

    fun load(c: Context): Loaded {
        val app = c.applicationContext
        val dl = Content.dir.resolve(FILE)
        if (dl.exists()) {
            try {
                check(signedLikeUs(app, dl)) { "підпис коду не збігається" }
                return Loaded(open(app, dl), "завантажений")
            } catch (e: Throwable) {
                Content.clearDownloaded() // битий код не повинен валити запуск: повертаємось до вбудованого
            }
        }
        val bundled = File(File(app.filesDir, "code").apply { mkdirs() }, "bundled-${BuildConfig.VERSION_CODE}.apk")
        if (!bundled.exists()) {
            File(app.filesDir, "code").listFiles()?.forEach { it.delete() }
            app.assets.open(FILE).use { i -> bundled.outputStream().use { o -> i.copyTo(o) } }
        }
        return Loaded(open(app, bundled), "вбудований")
    }

    private fun open(app: Context, apk: File): GameEntry {
        apk.setReadOnly()
        val loader = DexClassLoader(apk.absolutePath, null, null, CodeLoader::class.java.classLoader)
        return Class.forName(ENTRY, true, loader).getDeclaredConstructor().newInstance() as GameEntry
    }

    /** Мінімальний API, якого вимагає код із маніфесту; більший за наш означає, що потрібен новий APK. */
    fun apiOk(manifest: JSONObject) = manifest.optInt("api", 1) <= API_LEVEL

    @Suppress("DEPRECATION")
    private fun signedLikeUs(app: Context, apk: File): Boolean {
        val pm = app.packageManager
        val flag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val theirs = pm.getPackageArchiveInfo(apk.absolutePath, flag) ?: return false
        val ours = pm.getPackageInfo(app.packageName, flag)
        fun certs(p: android.content.pm.PackageInfo): Set<String> {
            val sigs = if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners else p.signatures
            return sigs?.map { hex(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }?.toSet() ?: emptySet()
        }
        val a = certs(theirs)
        return a.isNotEmpty() && a == certs(ours)
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}
