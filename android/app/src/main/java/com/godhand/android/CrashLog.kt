package com.godhand.android

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/** Пише помилку в файл при краші, а при наступному запуску гра її показує. */
object CrashLog {
    private fun file(c: Context) = File(c.filesDir, "crash.txt")

    fun install(c: Context) {
        val app = c.applicationContext
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                file(app).writeText("v${BuildConfig.VERSION_CODE} потік ${t.name}\n$sw")
            } catch (_: Throwable) { }
            old?.uncaughtException(t, e)
        }
    }

    /** Повернути текст попереднього краша і прибрати файл. */
    fun take(c: Context): String? {
        val f = file(c)
        if (!f.exists()) return null
        val s = f.readText()
        f.delete()
        return s
    }
}
