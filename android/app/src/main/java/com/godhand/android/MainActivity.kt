package com.godhand.android

import android.app.Activity
import android.os.Bundle

class MainActivity : Activity() {
    private lateinit var view: GameView
    private lateinit var updater: Updater

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        Content.init(this)
        Content.load()
        updater = Updater(this) { Content.load() } // новий контент підхоплюється без перезапуску
        view = GameView(this, updater) { finish() }
        view.crash = CrashLog.take(this)
        setContentView(view)
        updater.check() // автоперевірка при запуску
    }

    override fun onResume() {
        super.onResume()
        view.start()
        updater.onResume() // продовжити, лише якщо щойно дали дозвіл
        if (view.inMenu) updater.tryAutoInstall()
    }
    override fun onPause() { super.onPause(); view.stop() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!view.onBack()) super.onBackPressed()
    }
}
