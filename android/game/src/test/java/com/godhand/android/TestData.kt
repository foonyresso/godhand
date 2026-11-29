package com.godhand.android

import com.godhand.android.content.WorldConfig
import java.io.File

/** Test helpers: the real content files from android/content. */
object TestData {
    private fun contentDir(): File {
        System.getenv("GODHAND_CONTENT")?.let { return File(it) }
        var d: File? = File("").absoluteFile
        while (d != null) {
            val c = File(d, "content/world.json")
            if (c.exists()) return c.parentFile
            val c2 = File(d, "android/content/world.json")
            if (c2.exists()) return c2.parentFile
            d = d.parentFile
        }
        throw IllegalStateException("content dir not found")
    }

    fun text(name: String): String = File(contentDir(), name).readText()
    val world: WorldConfig by lazy { WorldConfig.parse(text("world.json")) }
}
