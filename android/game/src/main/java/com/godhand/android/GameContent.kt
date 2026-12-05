package com.godhand.android

import com.godhand.android.api.GameHost
import com.godhand.android.content.ConfigLoader
import com.godhand.android.content.LoadedConfig
import org.json.JSONObject

/**
 * Контент-пакет, прочитаний у Stats, Sprites і конфіг нової гри. Файли віддає оболонка:
 * завантажений файл перекриває вбудований. Битий пакет замінюється вбудованим.
 */
object GameContent {
    private var host: GameHost? = null

    @Volatile var config: LoadedConfig? = null
    @Volatile var shellVersion = 0
    @Volatile var packageVersion = 0

    /**
     * Єдиний номер версії для гравця. Оболонка і пакет гри беруть номер з одного лічильника збірок CI,
     * тому більший з двох і є актуальна версія: вона лише зростає і однакова скрізь.
     */
    val version: Int get() = maxOf(shellVersion, packageVersion, host?.packageVersion ?: 0)

    fun init(h: GameHost) {
        host = h
        shellVersion = h.shellVersion
        packageVersion = h.packageVersion
    }

    fun load() {
        val h = host ?: return
        try {
            apply(h)
        } catch (e: Exception) {
            h.clearDownloaded()
            // битий вбудований пакет не повинен валити запуск: лишаються значення за замовчуванням
            try { apply(h) } catch (e2: Exception) { }
        }
    }

    private fun apply(h: GameHost) {
        config = ConfigLoader.load(
            { name -> h.downloaded(name)?.let { String(it) } },
            { name -> String(h.bundled(name) ?: throw IllegalStateException("нема вбудованого $name")) },
        )
        Stats.load(JSONObject(String(h.content("units.json")!!)))
        Sprites.build(JSONObject(String(h.content("sprites.json")!!)))
    }
}
