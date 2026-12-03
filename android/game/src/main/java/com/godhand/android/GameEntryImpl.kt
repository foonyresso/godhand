package com.godhand.android

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.WindowManager
import com.godhand.android.api.GameEntry
import com.godhand.android.api.GameHost
import com.godhand.android.api.GameInstance
import com.godhand.android.ui.RotatedFrame

/** Точка входу коду гри: оболонка створює її за назвою з маніфесту пакета. */
class GameEntryImpl : GameEntry {
    override fun create(activity: Activity, host: GameHost): GameInstance {
        edgeToEdge(activity)
        GameContent.init(host)
        GameContent.load()
        val view = GameView(activity, host.updater) { host.exit() }
        val frame = RotatedFrame(activity, view) // картинка завжди горизонтальна, телефон крутиться вільно
        return object : GameInstance {
            override val view: View get() = frame
            override val inMenu: Boolean get() = view.inMenu
            override fun start() = view.start()
            override fun stop() = view.stop()
            override fun onBack(): Boolean = view.onBack()
            override fun reloadContent() = GameContent.load()
            override fun showCrash(text: String?) { view.crash = text }
        }
    }

    /** Гра на весь екран: під виїмкою камери, смугою жестів і панелями, без чорних полів. Це лише код гри, оболонка не змінюється. */
    @Suppress("DEPRECATION")
    private fun edgeToEdge(activity: Activity) {
        val w = activity.window
        if (Build.VERSION.SDK_INT >= 28) {
            w.attributes = w.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        }
        w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        w.statusBarColor = 0
        w.navigationBarColor = 0
        if (Build.VERSION.SDK_INT >= 29) { w.isNavigationBarContrastEnforced = false }
        val flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        val decor = w.decorView
        decor.systemUiVisibility = flags
        decor.setOnSystemUiVisibilityChangeListener { decor.systemUiVisibility = flags }
    }
}
