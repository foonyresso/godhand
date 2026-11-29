package com.godhand.android

import android.app.Activity
import android.os.Bundle
import com.godhand.android.api.GameHost
import com.godhand.android.api.GameInstance
import com.godhand.android.api.UpdateApi

/**
 * Оболонка: вікно, оновлення й завантаження коду гри (game.apk). Уся гра живе в коді гри,
 * тому звичайні зміни гри не потребують нового APK.
 */
class MainActivity : Activity() {
    private lateinit var game: GameInstance
    private lateinit var updater: Updater
    private var codePending = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        Content.init(this)
        updater = Updater(this) { codeChanged ->
            if (codeChanged) codePending = true // новий код підхопимо, коли гравець вийде в меню
            else if (::game.isInitialized) game.reloadContent()
            applyCode()
        }
        val host = object : GameHost {
            override val updater: UpdateApi get() = this@MainActivity.updater
            override val shellVersion get() = BuildConfig.VERSION_CODE
            override val packageVersion get() = Content.version
            override fun content(name: String) = Content.bytes(name)
            override fun downloaded(name: String) = Content.downloaded(name)
            override fun bundled(name: String) = Content.bundled(name)
            override fun clearDownloaded() = Content.clearDownloaded()
            override fun exit() = finish()
        }
        updater.onMenu = { applyCode() }
        game = CodeLoader.load(this).entry.create(this, host)
        game.showCrash(CrashLog.take(this))
        setContentView(game.view)
        updater.check() // автоперевірка при запуску
    }

    /** Новий код вантажимо лише в меню, щоб не обірвати партію. */
    private fun applyCode() {
        if (codePending && game.inMenu) { codePending = false; recreate() }
    }

    override fun onResume() {
        super.onResume()
        game.start()
        updater.onResume() // продовжити, лише якщо щойно дали дозвіл
        if (game.inMenu) { updater.tryAutoInstall(); applyCode() }
    }
    override fun onPause() { super.onPause(); game.stop() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!game.onBack()) super.onBackPressed()
    }
}
