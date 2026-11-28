package com.godhand.android

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class UpdateState { IDLE, CHECKING, UP_TO_DATE, DOWNLOADING, READY, ERROR }

/**
 * Внутрішній апдейтер: шукає нову версію в GitHub Releases (теги `android-vN`),
 * качає APK з прогресом і запускає системне встановлення.
 */
class Updater(private val activity: Activity) {
    companion object {
        const val REPO = "foonyresso/godhand"
        const val TAG_PREFIX = "android-v"
    }

    @Volatile var state = UpdateState.IDLE
    @Volatile var progress = 0f
    @Volatile var newVersion = 0
    @Volatile var message = ""

    private val main = Handler(Looper.getMainLooper())
    private val apk = File(File(activity.cacheDir, "updates").apply { mkdirs() }, "update.apk")
    private var busy = false

    /** Перевірити нову версію; якщо є, одразу качати. */
    fun check() {
        if (busy) return
        busy = true
        state = UpdateState.CHECKING
        Thread {
            try {
                val rel = latestRelease()
                if (rel == null || rel.first <= BuildConfig.VERSION_CODE) {
                    state = UpdateState.UP_TO_DATE
                } else {
                    newVersion = rel.first
                    download(rel.second)
                    state = UpdateState.READY
                    main.post { install() }
                }
            } catch (e: Exception) {
                message = e.message ?: "помилка"
                state = UpdateState.ERROR
            } finally {
                busy = false
            }
        }.start()
    }

    /** Повернути (номер версії, посилання на APK) найновішого релізу. */
    private fun latestRelease(): Pair<Int, String>? {
        val json = open("https://api.github.com/repos/$REPO/releases?per_page=20")
            .inputStream.bufferedReader().use { it.readText() }
        val arr = JSONArray(json)
        var best: Pair<Int, String>? = null
        for (i in 0 until arr.length()) {
            val r = arr.getJSONObject(i)
            val tag = r.getString("tag_name")
            if (!tag.startsWith(TAG_PREFIX) || r.optBoolean("draft")) continue
            val n = tag.removePrefix(TAG_PREFIX).toIntOrNull() ?: continue
            val assets = r.getJSONArray("assets")
            for (j in 0 until assets.length()) {
                val a = assets.getJSONObject(j)
                if (a.getString("name").endsWith(".apk") && (best == null || n > best.first)) {
                    best = n to a.getString("browser_download_url")
                }
            }
        }
        return best
    }

    private fun download(url: String) {
        state = UpdateState.DOWNLOADING
        progress = 0f
        val c = open(url)
        val total = c.contentLengthLong
        apk.delete()
        c.inputStream.use { input ->
            apk.outputStream().use { out ->
                val buf = ByteArray(32 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (total > 0) progress = done.toFloat() / total
                }
            }
        }
        progress = 1f
    }

    private fun open(url: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.instanceFollowRedirects = true
        c.setRequestProperty("Accept", "application/vnd.github+json")
        if (c.responseCode !in 200..299) throw RuntimeException("HTTP ${c.responseCode}")
        return c
    }

    /** Запустити встановлення завантаженого APK (потрібен дозвіл на встановлення з цього джерела). */
    fun install() {
        if (state != UpdateState.READY || !apk.exists()) return
        if (!activity.packageManager.canRequestPackageInstalls()) {
            activity.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
            )
            return // після дозволу onResume викличе install() ще раз
        }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", apk)
        activity.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }
}
