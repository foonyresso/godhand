package com.godhand.android

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.godhand.android.api.API_LEVEL
import com.godhand.android.api.UpdateApi
import com.godhand.android.api.UpdateState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Два види оновлень через GitHub Releases:
 *  - контент (`content-vN`): качаються лише ті файли пакета, чий хеш змінився; гра перечитує їх на льоту;
 *  - застосунок (`android-vN`): повний APK, потрібен лише коли змінилась сама оболонка.
 */
class Updater(private val activity: Activity, private val onContentUpdated: (codeChanged: Boolean) -> Unit) : UpdateApi {
    companion object {
        const val REPO = "foonyresso/godhand"
        const val APK_PREFIX = "android-v"
        const val CONTENT_PREFIX = "content-v"
    }

    @Volatile override var state: UpdateState = UpdateState.IDLE
    @Volatile override var progress: Float = 0f
    @Volatile override var newVersion: Int = 0
    @Volatile override var label: String = ""
    @Volatile var message = ""

    private val main = Handler(Looper.getMainLooper())
    private val apk = File(File(activity.cacheDir, "updates").apply { mkdirs() }, "update.apk")
    private var busy = false
    private var permissionPending = false
    private var autoInstallPending = false

    /** Хост каже, чи можна зараз ставити оновлення (ні, поки відкрита партія). */
    @Volatile override var canInstallNow: () -> Boolean = { true }

    override fun check() {
        if (busy) return
        busy = true
        state = UpdateState.CHECKING
        message = ""
        Thread {
            try {
                run()
            } catch (e: Exception) {
                message = e.message ?: "помилка"
                state = UpdateState.ERROR
            } finally {
                busy = false
            }
        }.start()
    }

    private class Rel(val n: Int, val assets: Map<String, String>)

    private fun run() {
        val arr = JSONArray(text("https://api.github.com/repos/$REPO/releases?per_page=30"))
        var bestApk: Rel? = null
        var bestContent: Rel? = null
        for (i in 0 until arr.length()) {
            val r = arr.getJSONObject(i)
            if (r.optBoolean("draft")) continue
            val tag = r.getString("tag_name")
            val assets = HashMap<String, String>()
            val a = r.getJSONArray("assets")
            for (j in 0 until a.length()) assets[a.getJSONObject(j).getString("name")] = a.getJSONObject(j).getString("browser_download_url")
            if (tag.startsWith(APK_PREFIX)) {
                val n = tag.removePrefix(APK_PREFIX).toIntOrNull() ?: continue
                if (bestApk == null || n > bestApk.n) bestApk = Rel(n, assets)
            } else if (tag.startsWith(CONTENT_PREFIX)) {
                val n = tag.removePrefix(CONTENT_PREFIX).toIntOrNull() ?: continue
                if (bestContent == null || n > bestContent.n) bestContent = Rel(n, assets)
            }
        }
        val apkUrl = bestApk?.assets?.entries?.firstOrNull { it.key.endsWith(".apk") }?.value
        if (bestApk != null && apkUrl != null && bestApk.n > BuildConfig.VERSION_CODE) {
            newVersion = bestApk.n
            label = "застосунку"
            downloadFile(apkUrl, apk, 0, 1, 0L)
            state = UpdateState.READY
            autoInstallPending = true
            main.post { tryAutoInstall() }
            return
        }
        if (bestContent != null && bestContent.n > Content.version) {
            updateContent(bestContent)
            return
        }
        state = UpdateState.UP_TO_DATE
    }

    private fun updateContent(rel: Rel) {
        val manifestUrl = rel.assets["manifest.json"] ?: throw RuntimeException("нема manifest.json")
        val m = JSONObject(text(manifestUrl))
        if (m.optInt("minShell", 0) > BuildConfig.VERSION_CODE || m.optInt("api", 1) > API_LEVEL) { state = UpdateState.UP_TO_DATE; return }
        val files = m.getJSONArray("files")
        val changed = ArrayList<JSONObject>()
        var total = 0L
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            if (Content.sha256(f.getString("name")) != f.getString("sha256")) {
                changed.add(f); total += f.getLong("size")
            }
        }
        newVersion = rel.n
        label = "контенту"
        if (changed.isNotEmpty()) {
            state = UpdateState.DOWNLOADING
            progress = 0f
            var done = 0L
            val tmps = ArrayList<Pair<String, File>>()
            for (f in changed) {
                val name = f.getString("name")
                val url = rel.assets[name] ?: throw RuntimeException("нема файлу $name")
                val tmp = File(Content.dir, "$name.tmp")
                downloadFile(url, tmp, 0, 1, 0L) { n -> done += n; progress = if (total > 0) done.toFloat() / total else 1f }
                if (Content.sha256(tmp) != f.getString("sha256")) { tmp.delete(); throw RuntimeException("хеш $name не збігся") }
                tmps.add(name to tmp)
            }
            for ((name, tmp) in tmps) Content.install(name, tmp)
        }
        Content.version = rel.n
        message = if (changed.isEmpty()) "" else "Контент оновлено (${changed.size} ф.)"
        state = UpdateState.UP_TO_DATE
        if (changed.isNotEmpty()) main.post { onContentUpdated(changed.any { it.getString("name") == CodeLoader.FILE }) }
    }

    private fun text(url: String): String = open(url).inputStream.bufferedReader().use { it.readText() }

    private fun downloadFile(url: String, to: File, a: Int, b: Int, c: Long, onBytes: ((Int) -> Unit)? = null) {
        state = UpdateState.DOWNLOADING
        val con = open(url)
        val total = con.contentLengthLong
        to.parentFile?.mkdirs()
        to.delete()
        con.inputStream.use { input ->
            to.outputStream().use { out ->
                val buf = ByteArray(32 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (onBytes != null) onBytes(n) else if (total > 0) progress = done.toFloat() / total
                }
            }
        }
        if (onBytes == null) progress = 1f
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

    /** Викликається з onResume: продовжити встановлення лише після видачі дозволу. */
    fun onResume() {
        if (permissionPending && activity.packageManager.canRequestPackageInstalls()) {
            permissionPending = false
            install()
        }
    }

    /** Встановити, якщо оновлення вже завантажене й очікує на меню. Хост викликає це при виході в меню. */
    /** Хост кличе це, коли відкрилось меню: тут безпечно підміняти код. */
    var onMenu: () -> Unit = {}

    override fun tryAutoInstall() {
        onMenu()
        if (autoInstallPending) requestInstall()
    }

    /** Те саме для натискання кнопки: посеред партії не ставимо, а чекаємо меню. */
    override fun requestInstall() {
        if (state != UpdateState.READY) return
        if (!canInstallNow()) { autoInstallPending = true; return }
        autoInstallPending = false
        install()
    }

    override fun statusText(): String? = when (state) {
        UpdateState.CHECKING -> "Перевірка оновлень…"
        UpdateState.DOWNLOADING -> "Завантаження $label v$newVersion: ${(progress * 100).toInt()}%"
        UpdateState.READY ->
            if (canInstallNow()) "Оновлення v$newVersion готове. Натисни «Оновити»"
            else "Оновлення v$newVersion готове: встановиться в меню"
        UpdateState.UP_TO_DATE -> message.ifEmpty { "Остання версія" }
        UpdateState.ERROR -> "Помилка оновлення: $message"
        else -> null
    }

    /** Запустити встановлення завантаженого APK (потрібен дозвіл на встановлення з цього джерела). */
    private fun install() {
        if (state != UpdateState.READY || !apk.exists()) return
        if (!activity.packageManager.canRequestPackageInstalls()) {
            permissionPending = true
            activity.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
            )
            return
        }
        // Запускаємо встановлення лише один раз: скасувати його можна, але воно не повторюється саме
        state = UpdateState.UP_TO_DATE
        message = "Встановлення оновлення…"
        // Встановлення через PackageInstaller. На Android 12+ для оновлень, які ставить наш же застосунок,
        // система може обійтись без підтвердження (USER_ACTION_NOT_REQUIRED).
        Thread {
            try {
                val pi = activity.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                if (Build.VERSION.SDK_INT >= 31) {
                    params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
                val id = pi.createSession(params)
                pi.openSession(id).use { session ->
                    apk.inputStream().use { input ->
                        session.openWrite("update.apk", 0, apk.length()).use { out ->
                            input.copyTo(out)
                            session.fsync(out)
                        }
                    }
                    val intent = Intent(activity, InstallReceiver::class.java).setAction("com.godhand.android.INSTALL")
                    val pending = PendingIntent.getBroadcast(
                        activity, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    )
                    session.commit(pending.intentSender)
                }
            } catch (e: Exception) {
                message = e.message ?: "помилка встановлення"
                state = UpdateState.ERROR
            }
        }.start()
    }
}
